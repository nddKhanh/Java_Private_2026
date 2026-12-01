package com.antcolonywars.server;

import com.antcolonywars.core.GameEvent;
import com.antcolonywars.core.MatchState;

import java.util.List;
import java.util.Map;

/**
 * Confirmed match state for one connection.
 * viewerTeamId is the team this connection plays for, or null for a spectator;
 * queues holds the pending commands of the viewer's own bots keyed by bot id;
 * rejections lists the viewer's commands that failed on their turn during this update;
 * speed is the number of ticks per second; maxUnitsPerTeam is the unit cap of every team;
 * moveTicks is how many ticks one step takes for each unit type;
 * vision holds the torchlight radii, or null when the whole map is shown;
 * tutorial is the current tutorial step, or null outside the tutorial.
 */
public record StateUpdatedMessage(
        String type,
        int schemaVersion,
        String matchId,
        long revision,
        long sequence,
        String viewerTeamId,
        MatchState state,
        List<GameEvent> events,
        Map<String, List<QueuedCommandView>> queues,
        List<RejectionMessage> rejections,
        int speed,
        int maxUnitsPerTeam,
        Map<String, Integer> moveTicks,
        GameProfileProperties.Vision vision,
        TutorialDirector.View tutorial
) {
    public StateUpdatedMessage {
        events = List.copyOf(events);
        queues = Map.copyOf(queues);
        rejections = List.copyOf(rejections);
        moveTicks = Map.copyOf(moveTicks);
    }

    public static StateUpdatedMessage from(
            String viewerTeamId,
            MatchState state,
            List<GameEvent> events,
            Map<String, List<QueuedCommandView>> queues,
            List<RejectionMessage> rejections,
            int speed,
            int maxUnitsPerTeam,
            Map<String, Integer> moveTicks,
            GameProfileProperties.Vision vision,
            TutorialDirector.View tutorial
    ) {
        return new StateUpdatedMessage(
                "STATE_UPDATED",
                GameWebSocketHandler.SCHEMA_VERSION,
                state.matchId(),
                state.revision(),
                state.eventSequence(),
                viewerTeamId,
                state,
                events,
                queues,
                rejections,
                speed,
                maxUnitsPerTeam,
                moveTicks,
                vision,
                tutorial
        );
    }
}
