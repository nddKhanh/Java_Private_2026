package com.antcolonywars.desktop;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;

/**
 * Loopback endpoint the game web page calls: {@code GET /status} tells it Desktop is running,
 * {@code POST /run} compiles and runs the saved Main.java and answers with the output.
 * Only pages served from this machine, the local network or the online game may call it, and it never accepts source code.
 */
final class LocalRunServer implements AutoCloseable {
    static final int PORT = 17321;
    private static final int MAX_BODY_BYTES = 8 * 1024;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    private final Function<LocalRunner.Request, LocalRunner.Outcome> runner;
    private final int requestedPort;
    private final String webOrigin = onlineOrigin();
    private HttpServer server;
    private ExecutorService executor;

    LocalRunServer(Function<LocalRunner.Request, LocalRunner.Outcome> runner, int requestedPort) {
        this.runner = Objects.requireNonNull(runner, "runner");
        this.requestedPort = requestedPort;
    }

    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", requestedPort), 0);
        server.createContext("/status", exchange -> handle(exchange, "GET", () -> Map.of("ok", true)));
        server.createContext("/run", exchange -> handle(exchange, "POST", () -> run(exchange)));
        executor = Executors.newVirtualThreadPerTaskExecutor();
        server.setExecutor(executor);
        server.start();
    }

    int port() {
        return server.getAddress().getPort();
    }

    @Override
    public void close() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
        if (executor != null) {
            executor.close();
            executor = null;
        }
    }

    private interface Body {
        Object get() throws IOException;
    }

    private void handle(HttpExchange exchange, String method, Body body) throws IOException {
        try (exchange) {
            String origin = exchange.getRequestHeaders().getFirst("Origin");
            if (origin != null && !allowedOrigin(origin) && !sameOrigin(origin, webOrigin)) {
                send(exchange, 403, Map.of("ok", false, "output", "Desktop chỉ nhận yêu cầu từ trang game."));
                return;
            }
            if (origin != null) {
                exchange.getResponseHeaders().set("Access-Control-Allow-Origin", origin);
                exchange.getResponseHeaders().set("Vary", "Origin");
            }
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().set("Access-Control-Allow-Methods", method);
                exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
                // Chrome and Edge ask before a page on the network may call a loopback address.
                exchange.getResponseHeaders().set("Access-Control-Allow-Private-Network", "true");
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            if (!method.equals(exchange.getRequestMethod())) {
                send(exchange, 405, Map.of("ok", false, "output", "Phương thức không được hỗ trợ."));
                return;
            }
            send(exchange, 200, body.get());
        }
    }

    private LocalRunner.Outcome run(HttpExchange exchange) throws IOException {
        byte[] body = exchange.getRequestBody().readNBytes(MAX_BODY_BYTES + 1);
        if (body.length > MAX_BODY_BYTES) {
            return new LocalRunner.Outcome(false, "Yêu cầu quá lớn.");
        }
        LocalRunner.Request request;
        try {
            request = objectMapper.readValue(body, LocalRunner.Request.class);
        } catch (IOException exception) {
            return new LocalRunner.Outcome(false, "Yêu cầu không hợp lệ.");
        }
        return runner.apply(request);
    }

    private void send(HttpExchange exchange, int status, Object payload) throws IOException {
        byte[] bytes = objectMapper.writeValueAsBytes(payload);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    /** web.origin in online.properties; empty when the game is not online. */
    private static String onlineOrigin() {
        Properties properties = new Properties();
        try (InputStream input = LocalRunServer.class.getResourceAsStream("/online.properties")) {
            if (input != null) {
                properties.load(input);
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        return properties.getProperty("web.origin", "").trim();
    }

    static boolean sameOrigin(String origin, String webOrigin) {
        String expected = webOrigin.endsWith("/") ? webOrigin.substring(0, webOrigin.length() - 1) : webOrigin;
        return expected.startsWith("https://") && expected.equalsIgnoreCase(origin);
    }

    /** Pages served from this machine or a private network address, such as the game web on the LAN. */
    static boolean allowedOrigin(String origin) {
        try {
            String host = URI.create(origin).getHost();
            if (host == null) {
                return false;
            }
            if (host.equalsIgnoreCase("localhost")) {
                return true;
            }
            if (!host.matches("[0-9.]+")) {
                return false;
            }
            InetAddress address = InetAddress.getByName(host);
            return address.isLoopbackAddress() || address.isSiteLocalAddress();
        } catch (IllegalArgumentException | UnknownHostException exception) {
            return false;
        }
    }
}
