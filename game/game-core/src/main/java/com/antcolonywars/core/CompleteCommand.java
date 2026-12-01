package com.antcolonywars.core;

import java.util.Objects;

/** Issued by the server when a building's construction time is over; it makes the building work. */
public record CompleteCommand(String commandId, String actorTeamId, String buildingId) implements ActionCommand {
    public CompleteCommand {
        Objects.requireNonNull(commandId, "commandId");
        Objects.requireNonNull(actorTeamId, "actorTeamId");
        Objects.requireNonNull(buildingId, "buildingId");
    }

    @Override
    public String unitId() {
        return buildingId;
    }
}
