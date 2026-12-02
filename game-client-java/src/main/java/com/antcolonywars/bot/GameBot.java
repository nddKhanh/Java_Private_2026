package com.antcolonywars.bot;

import com.antcolonywars.client.Direction;
import com.antcolonywars.client.BuildingType;
import com.antcolonywars.client.GameState;
import com.antcolonywars.core.UnitType;

public interface GameBot extends AutoCloseable {
    GameBot selectUnit(String unitId);

    String selectedUnitId();

    @Deprecated(forRemoval = true)
    GameState spawn(String unitId, String displayName, Direction direction);

    @Deprecated(forRemoval = true)
    GameState spawn(String unitId, String displayName, UnitType unitType, Direction direction);

    GameState spawn(String sourceId, String unitId, String displayName, UnitType unitType, Direction direction);

    /** Walks to the nearest mine within 2 cells when the worker stands on none, then harvests once. */
    GameState mine();

    GameState harvest();

    GameState build(String buildingId, BuildingType buildingType, Direction direction);

    GameState move(Direction direction);

    GameState waitTurn();

    GameState attack(Direction direction);

    GameState attack(String unitId, Direction direction);

    /** Attacks the nearest enemy in range, units before buildings; with nobody in range the unit stands still. */
    GameState attackNearest();

    /** Attacks whatever stands on cell (x, y) when it is in range. */
    GameState attackAt(int x, int y);

    GameState awaitSimulationIdle();

    GameState getLatestState();

    @Override
    void close();
}
