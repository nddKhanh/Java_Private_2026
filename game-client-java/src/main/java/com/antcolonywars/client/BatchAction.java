package com.antcolonywars.client;

import java.util.UUID;

public record BatchAction(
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
    public static BatchAction move(String unitId, Direction direction) {
        return action("MOVE", unitId, null, null, direction.name(), null, null, null);
    }

    public static BatchAction waitTurn(String unitId) {
        return action("WAIT", unitId, null, null, null, null, null, null);
    }

    public static BatchAction attack(String unitId, Direction direction) {
        return action("ATTACK", unitId, null, null, direction.name(), null, null, null);
    }

    /** Attacks the nearest enemy in range, or stands still one tick when there is none. */
    public static BatchAction attackNearest(String unitId) {
        return action("ATTACK", unitId, null, null, null, null, null, null);
    }

    /** Attacks whatever stands on cell (x, y). */
    public static BatchAction attackAt(String unitId, int x, int y) {
        BatchAction action = action("ATTACK", unitId, null, null, null, null, null, null);
        return new BatchAction(action.commandId(), action.action(), unitId, null, null, null, null, null, null, null, x, y);
    }

    public static BatchAction mine(String unitId) {
        return action("AUTO_HARVEST", unitId, null, null, null, null, null, null);
    }

    public static BatchAction harvest(String unitId) {
        return action("HARVEST", unitId, null, null, null, null, null, null);
    }

    public static BatchAction build(
            String unitId,
            String buildingId,
            BuildingType buildingType,
            Direction direction
    ) {
        return action("BUILD", unitId, null, null, direction.name(), buildingId, buildingType.name(), null);
    }

    public static BatchAction spawn(
            String sourceId,
            String unitId,
            String displayName,
            String unitType,
            Direction direction
    ) {
        if (sourceId == null || sourceId.isBlank()) {
            throw missingProductionSource();
        }
        return action("SPAWN", unitId, displayName, unitType, direction.name(), null, null, sourceId);
    }

    @Deprecated(forRemoval = true)
    public static BatchAction spawn(
            String unitId,
            String displayName,
            String unitType,
            Direction direction
    ) {
        throw missingProductionSource();
    }

    private static GameClientException missingProductionSource() {
        return new GameClientException(
                "PRODUCTION_SOURCE_REQUIRED",
                "Thiếu ID công trình sản xuất. Hãy truyền sourceId của HQ hoặc BARRACKS."
        );
    }

    private static BatchAction action(
            String action,
            String unitId,
            String displayName,
            String unitType,
            String direction,
            String buildingId,
            String buildingType,
            String sourceId
    ) {
        return new BatchAction(
                UUID.randomUUID().toString(), action, unitId, displayName, unitType,
                direction, null, buildingId, buildingType, sourceId, null, null
        );
    }
}
