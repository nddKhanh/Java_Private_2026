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

    @Autowired
    public SimulationTicker(
            MatchRegistry matchRegistry, GameWebSocketHandler webSocketHandler, TutorialService tutorialService
    ) {
        this.matchRegistry = matchRegistry;
        this.webSocketHandler = webSocketHandler;
        this.tutorialService = tutorialService;
    }

    SimulationTicker(MatchCoordinator coordinator, GameWebSocketHandler webSocketHandler) {
        this(new MatchRegistry(coordinator), webSocketHandler, null);
    }

    /** Runs at the fastest match speed; each match advances only on the share of ticks its speed allows. */
    @Scheduled(fixedRate = 1000 / MatchCoordinator.MAX_SPEED)
    public void tick() {
        for (QueueTickResult result : matchRegistry.advanceDueTicks()) {
            webSocketHandler.broadcastSimulationUpdate(result);
            if (tutorialService != null && tutorialService.afterTick(result)) {
                webSocketHandler.broadcastSettings(result.state().matchId());
            }
        }
    }
}
