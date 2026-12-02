package com.antcolonywars.core;

import java.util.List;
import java.util.Objects;

/**
 * Outcome of one simulation tick: the queue heads that ran, projectile and tower updates, failed commands, and the
 * cells of the mines that blew up during it.
 */
public record QueueTickResult(
        MatchState state, List<GameEvent> events, List<CommandRejection> rejections, List<Position> explosions
) {
    public QueueTickResult {
        Objects.requireNonNull(state, "state");
        events = List.copyOf(events);
        rejections = List.copyOf(rejections);
        explosions = List.copyOf(explosions);
    }

    public QueueTickResult(MatchState state, List<GameEvent> events, List<CommandRejection> rejections) {
        this(state, events, rejections, List.of());
    }

    public boolean changed() {
        return !events.isEmpty() || !rejections.isEmpty();
    }
}
