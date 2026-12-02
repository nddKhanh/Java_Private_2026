package com.antcolonywars.core;

import java.util.Objects;

/**
 * Harvests once on its own: walks to the nearest mine within REACH cells first when the worker stands on none.
 * The queue keeps it until the harvest itself runs; every step before is an ordinary MOVE.
 */
public record AutoHarvestCommand(String commandId, String actorTeamId, String unitId) implements ActionCommand {
    /** Cells around the worker, corners included, in which it looks for a mine. */
    public static final int REACH = 2;

    public AutoHarvestCommand {
        Objects.requireNonNull(commandId, "commandId");
        Objects.requireNonNull(actorTeamId, "actorTeamId");
        Objects.requireNonNull(unitId, "unitId");
    }
}
