package com.antcolonywars.server;

import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@Component
public class TokenHandshakeInterceptor implements HandshakeInterceptor {
    public static final String TEAM_ID_ATTRIBUTE = "teamId";
    /** The team a spectator played for until it lost. */
    public static final String LOST_TEAM_ATTRIBUTE = "lostTeamId";
    public static final String MATCH_ID_ATTRIBUTE = "matchId";

    /** Set when the client can put a state together from what changed. */
    static final String DELTA_ATTRIBUTE = "delta";

    private final AccountService accountService;
    private final MatchRegistry matchRegistry;
    private final GameProfileProperties profile;
    private final LobbyService lobbyService;
    private final TutorialService tutorialService;
    private final OnlineProperties online;
    private final BotMatchService botMatchService;

    public TokenHandshakeInterceptor(
            AccountService accountService,
            MatchRegistry matchRegistry,
            GameProfileProperties profile,
            LobbyService lobbyService,
            TutorialService tutorialService,
            OnlineProperties online,
            BotMatchService botMatchService
    ) {
        this.accountService = accountService;
        this.matchRegistry = matchRegistry;
        this.profile = profile;
        this.lobbyService = lobbyService;
        this.tutorialService = tutorialService;
        this.online = online;
        this.botMatchService = botMatchService;
    }

    @Override
    public boolean beforeHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Map<String, Object> attributes
    ) {
        String query = request.getURI().getRawQuery();
        String matchId = queryParameter(query, "matchId");
        if (matchId == null || matchId.isBlank()) {
            matchId = profile.matchId();
        }
        MatchCoordinator coordinator = matchRegistry.find(matchId).orElse(null);
        if (coordinator == null) {
            return false;
        }
        boolean sampleMatch = profile.matchIds().contains(matchId);
        if (sampleMatch && online.enabled()) {
            return false;
        }
        attributes.put(MATCH_ID_ATTRIBUTE, matchId);
        if ("1".equals(queryParameter(query, "delta"))) {
            attributes.put(DELTA_ATTRIBUTE, true);
        }

        String token = queryParameter(query, "token");
        if (token == null) {
            // Without a session only the sample matches can be watched, and only offline.
            return !online.enabled() && sampleMatch;
        }
        String teamId;
        if (tutorialService.owns(matchId)) {
            teamId = tutorialService.resolveTeamId(matchId, token);
        } else if (botMatchService.owns(matchId)) {
            teamId = botMatchService.resolveTeamId(matchId, token);
        } else if (lobbyService.isLobbyMatch(matchId)) {
            teamId = lobbyService.resolveTeamId(matchId, token);
            if (teamId == null) {
                String lost = lobbyService.lostTeam(matchId, token);
                if (lost != null) {
                    attributes.put(LOST_TEAM_ATTRIBUTE, lost);
                }
                // A spectator watches without control; other tokens are refused.
                return lobbyService.canSpectate(matchId, token);
            }
        } else {
            teamId = accountService.resolveTeamId(token);
            if (teamId == null && sampleMatch && "1".equals(queryParameter(query, "watch"))
                    && accountService.findAccount(token).isPresent()) {
                // The page of a player without a team watches a sample match; a bot of theirs is refused.
                return true;
            }
        }
        String resolvedTeamId = teamId;
        boolean teamExists = coordinator.state().teams().stream()
                .anyMatch(team -> team.id().equals(resolvedTeamId));
        if (teamId == null || !teamExists) {
            return false;
        }
        // A team without a headquarters has lost: its players only watch.
        if (tutorialService.owns(matchId) || !BotMatchService.fallenTeams(coordinator.state()).contains(teamId)) {
            attributes.put(TEAM_ID_ATTRIBUTE, teamId);
        } else {
            attributes.put(LOST_TEAM_ATTRIBUTE, teamId);
        }
        return true;
    }

    @Override
    public void afterHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Exception exception
    ) {
    }

    private String queryParameter(String query, String name) {
        if (query == null || query.isBlank()) {
            return null;
        }
        for (String pair : query.split("&")) {
            String[] parts = pair.split("=", 2);
            if (parts.length == 2 && URLDecoder.decode(parts[0], StandardCharsets.UTF_8).equals(name)) {
                return URLDecoder.decode(parts[1], StandardCharsets.UTF_8);
            }
        }
        return null;
    }
}
