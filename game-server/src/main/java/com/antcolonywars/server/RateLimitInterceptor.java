package com.antcolonywars.server;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.HandlerInterceptor;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Clock;
import java.util.HashMap;
import java.util.Map;

/**
 * Online only: caps the calls one address makes to the endpoints below in each time window.
 * Caps fit a whole class behind one address.
 */
final class RateLimitInterceptor implements HandlerInterceptor {
    private static final long MINUTE = 60_000;
    private static final int MAX_TRACKED = 10_000;
    private static final Map<String, Limit> LIMITS = Map.of(
            "/api/sessions", new Limit(120, MINUTE),
            "/api/accounts", new Limit(200, 60 * MINUTE),
            "/api/lobbies", new Limit(30, 60 * MINUTE),
            "/api/lobbies/bots", new Limit(30, 60 * MINUTE),
            "/api/lobbies/join", new Limit(120, MINUTE),
            "/api/bot-match", new Limit(200, 10 * MINUTE),
            "/api/tutorial", new Limit(200, 10 * MINUTE)
    );

    private final Clock clock;
    private final Map<String, Window> windows = new HashMap<>();

    RateLimitInterceptor(Clock clock) {
        this.clock = clock;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Limit limit = LIMITS.get(request.getServletPath());
        if (limit != null && "POST".equals(request.getMethod())
                && !allow(request.getServletPath() + ' ' + clientAddress(request), limit)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_REQUESTS", "Too many requests, try again later");
        }
        return true;
    }

    private synchronized boolean allow(String key, Limit limit) {
        long now = clock.millis();
        if (windows.size() >= MAX_TRACKED && !windows.containsKey(key)) {
            windows.values().removeIf(window -> window.endsAt <= now);
            if (windows.size() >= MAX_TRACKED) {
                return false;
            }
        }
        Window window = windows.get(key);
        if (window == null || window.endsAt <= now) {
            window = new Window(now + limit.millis());
            windows.put(key, window);
        }
        return ++window.calls <= limit.calls();
    }

    /**
     * The proxy connects from this machine and puts the player's address last in X-Forwarded-For.
     * Earlier entries, and the header from other machines, could be made up.
     */
    private static String clientAddress(HttpServletRequest request) {
        String remote = request.getRemoteAddr();
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded == null || !isLoopback(remote)) {
            return remote;
        }
        String last = forwarded.substring(forwarded.lastIndexOf(',') + 1).trim();
        return last.isEmpty() ? remote : last;
    }

    private static boolean isLoopback(String address) {
        try {
            return InetAddress.getByName(address).isLoopbackAddress();
        } catch (UnknownHostException exception) {
            return false;
        }
    }

    private record Limit(int calls, long millis) {
    }

    private static final class Window {
        private final long endsAt;
        private int calls;

        private Window(long endsAt) {
            this.endsAt = endsAt;
        }
    }
}
