package com.antcolonywars.core;

import java.util.Objects;

/**
 * Attack along a direction, at one cell, or, when both are null, the nearest enemy in range:
 * units before buildings, and standing still for one tick when nobody is in range.
 */
public record AttackCommand(String commandId, String actorTeamId, String unitId, Direction direction, Position target)
        implements ActionCommand {
    public AttackCommand {
        Objects.requireNonNull(commandId, "commandId");
        Objects.requireNonNull(actorTeamId, "actorTeamId");
        Objects.requireNonNull(unitId, "unitId");
        if (direction != null && target != null) {
            throw new IllegalArgumentException("An attack takes a direction or a target cell, not both");
        }
    }

    public AttackCommand(String commandId, String actorTeamId, String unitId, Direction direction) {
        this(commandId, actorTeamId, unitId, Objects.requireNonNull(direction, "direction"), null);
    }

    public AttackCommand(String commandId, String actorTeamId, String unitId, Position target) {
        this(commandId, actorTeamId, unitId, null, Objects.requireNonNull(target, "target"));
    }

    /** Attack the nearest enemy in range. */
    public static AttackCommand nearest(String commandId, String actorTeamId, String unitId) {
        return new AttackCommand(commandId, actorTeamId, unitId, null, null);
    }

    public boolean automatic() {
        return direction == null && target == null;
    }
}
