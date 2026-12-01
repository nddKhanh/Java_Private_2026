package com.antcolonywars.server;

/** targetX and targetY: the cell an ATTACK without a direction aims at; both null attack the nearest enemy. */
public record BatchCommandMessage(
        String commandId,
        String action,
        String unitId,
        String displayName,
        String unitType,
        String direction,
        String targetId,
        String buildingId,
        String buildingType,
        String sourceId,
        Integer targetX,
        Integer targetY
) {
}
