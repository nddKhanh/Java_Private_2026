package com.antcolonywars.server;

import com.antcolonywars.core.GameEvent;
import com.antcolonywars.core.MatchStatus;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/matches")
public final class MatchHistoryController {
    private final MatchPersistence persistence;
    private final MatchRegistry matchRegistry;
    private final LobbyService lobbyService;
    private final OnlineProperties online;

    public MatchHistoryController(
            MatchPersistence persistence, MatchRegistry matchRegistry, LobbyService lobbyService, OnlineProperties online
    ) {
        this.persistence = persistence;
        this.matchRegistry = matchRegistry;
        this.lobbyService = lobbyService;
        this.online = online;
    }

    /** Every match; online only the lobby matches the caller has joined. */
    @GetMapping
    public List<MatchRegistry.MatchRuntime> matches(
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        String token = token(authorization);
        return matchRegistry.runtimes().stream()
                .filter(match -> !online.enabled() || lobbyService.isMember(match.matchId(), token))
                .toList();
    }

    /** History shows both sides, so online players read it only once the match has ended. */
    @GetMapping("/{matchId}/history")
    public List<GameEvent> history(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable("matchId") String matchId
    ) {
        String token = token(authorization);
        boolean ended = matchRegistry.find(matchId)
                .map(match -> match.state().status() != MatchStatus.RUNNING).orElse(false);
        if (online.enabled() && !(lobbyService.canSpectate(matchId, token) && lobbyService.lostTeam(matchId, token) == null)
                && !(ended && lobbyService.isMember(matchId, token))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "HISTORY_HIDDEN", "This match history is not available");
        }
        return persistence.history(matchId);
    }

    private static String token(String authorization) {
        return authorization != null && authorization.startsWith("Bearer ") ? authorization.substring(7).trim() : null;
    }
}
