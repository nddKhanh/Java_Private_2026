package com.antcolonywars.server;

import com.antcolonywars.core.QueueTickResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public final class SimulationTicker {
    private final MatchRegistry matchRegistry;
    private final GameWebSocketHandler webSocketHandler;
    /** Null where no tutorial runs, such as in unit tests. */
    private final TutorialService tutorialService;
    /** Null where no match against the computer runs, such as in unit tests. */
    private final BotMatchService botMatchService;
    private final LobbyService lobbyService;

    @Autowired
    public SimulationTicker(
            MatchRegistry matchRegistry, GameWebSocketHandler webSocketHandler, TutorialService tutorialService,
            BotMatchService botMatchService, LobbyService lobbyService
    ) {
        this.matchRegistry = matchRegistry;
        this.webSocketHandler = webSocketHandler;
        this.tutorialService = tutorialService;
        this.botMatchService = botMatchService;
        this.lobbyService = lobbyService;
    }

    SimulationTicker(MatchCoordinator coordinator, GameWebSocketHandler webSocketHandler) {
        this(new MatchRegistry(coordinator), webSocketHandler, null, null, null);
    }

    /** Runs at the fastest match speed; each match advances only on the share of ticks its speed allows. */
    @Scheduled(fixedRate = 1000 / MatchCoordinator.MAX_SPEED)
    public void tick() {
        for (QueueTickResult result : matchRegistry.advanceDueTicks()) {
            webSocketHandler.broadcastSimulationUpdate(result);
            if (botMatchService != null) {
                String matchId = result.state().matchId();
                for (String team : botMatchService.afterTick(result)) {
                    lobbyService.seatFallenTeam(matchId, team);
                    webSocketHandler.defeat(matchId, team);
                }
            }
            if (tutorialService != null && tutorialService.afterTick(result)) {
                webSocketHandler.broadcastSettings(result.state().matchId());
            }
        }
    }
}
