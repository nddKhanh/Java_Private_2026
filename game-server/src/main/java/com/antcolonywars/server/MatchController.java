package com.antcolonywars.server;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/matches")
public final class MatchController {
    private final MatchRegistry matchRegistry;
    private final LobbyService lobbyService;
    private final OnlineProperties online;
    private final GameProfileProperties profile;

    public MatchController(
            MatchRegistry matchRegistry, LobbyService lobbyService, OnlineProperties online,
            GameProfileProperties profile
    ) {
        this.matchRegistry = matchRegistry;
        this.lobbyService = lobbyService;
        this.online = online;
        this.profile = profile;
    }

    /** The lobby matches the caller has joined, plus the sample matches offline. */
    @GetMapping
    public List<MatchRegistry.MatchRuntime> matches(
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        String token = token(authorization);
        return matchRegistry.runtimes().stream()
                .filter(match -> sampleOpen(match.matchId()) || lobbyService.isMember(match.matchId(), token))
                .toList();
    }

    /** Sample matches are open to everyone, and only offline. */
    private boolean sampleOpen(String matchId) {
        return !online.enabled() && profile.matchIds().contains(matchId);
    }

    private static String token(String authorization) {
        return authorization != null && authorization.startsWith("Bearer ") ? authorization.substring(7).trim() : null;
    }
}
