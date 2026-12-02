package com.antcolonywars.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Torches: cheap lights that units walk through; enemies put them out by stepping on them or aiming at them. */
class GameEngineTorchTest {
    private static final RuleSet RULES = new RuleSet(
            "torch-test", 30, 0, 0, 8, 0, 100,
            Map.of(
                    UnitType.WORKER, new RuleSet.UnitStats(25, 3, 1, 0, 0, 1, 1, 1, 1, 1),
                    UnitType.MELEE, new RuleSet.UnitStats(45, 6, 1, 0, 0, 1, 1, 1, 1, 1),
                    UnitType.RANGED, new RuleSet.UnitStats(30, 5, 4, 0, 0, 1, 1, 1, 1, 1),
                    UnitType.SIEGE, new RuleSet.UnitStats(50, 12, 6, 0, 0, 2, 1, 1, 1, 2),
                    UnitType.BOSS, new RuleSet.UnitStats(300, 15, 1, 0, 0, 2, 1, 1, 1, 1)
            ),
            Map.of(
                    BuildingType.BARRACKS, new RuleSet.BuildingStats(600, 150, 0, 0, 40),
                    BuildingType.TOWER, new RuleSet.BuildingStats(450, 100, 0, 0, 32),
                    BuildingType.WALL, new RuleSet.BuildingStats(300, 10, 0, 0, 8),
                    BuildingType.BRIDGE, new RuleSet.BuildingStats(150, 40, 0, 0, 16),
                    BuildingType.MINE, new RuleSet.BuildingStats(1, 10, 30, 20, 8),
                    BuildingType.ROCK, new RuleSet.BuildingStats(6, 0, 0, 0, 1),
                    BuildingType.TORCH, new RuleSet.BuildingStats(1, 10, 0, 5, 4)
            ),
            new RuleSet.TowerStats(6, 5, 1), new RuleSet.CommandLimits(40, 256), null, 4, 3
    );

    @Test
    void aTorchCostsWoodAndSulfur() {
        GameSession session = session(List.of(), new Unit("w", "BLUE", "WORKER", new Position(1, 1), 25, Direction.RIGHT));

        ApplyResult built = session.apply(new BuildCommand("build", "BLUE", "w", "t2", BuildingType.TORCH, Direction.DOWN));

        assertEquals(new Cost(10, 0, 5), RULES.buildingCost(BuildingType.TORCH));
        assertEquals(ErrorCode.INSUFFICIENT_RESOURCES, built.error(), "the team starts with nothing");
    }

    @Test
    void unitsOfBothSidesWalkThroughAndOnlyTheEnemyPutsItOut() {
        GameSession session = session(List.of(torch()),
                new Unit("own", "BLUE", "MELEE", new Position(2, 3), 45, Direction.UP),
                new Unit("foe", "RED", "MELEE", new Position(4, 2), 45, Direction.LEFT));

        assertTrue(session.apply(new MoveCommand("own-in", "BLUE", "own", Direction.UP)).accepted());
        assertNotNull(torch(session.state()), "an own unit stands on its torch");
        assertTrue(session.apply(new MoveCommand("own-out", "BLUE", "own", Direction.UP)).accepted());
        assertTrue(session.apply(new MoveCommand("foe-near", "RED", "foe", Direction.LEFT)).accepted());
        assertTrue(session.apply(new MoveCommand("foe-in", "RED", "foe", Direction.LEFT)).accepted());

        assertNull(torch(session.state()), "an enemy stepping on it puts it out");
        assertEquals(45, unit(session.state(), "foe").hp());
    }

    @Test
    void aPlainHitAndTowersLeaveATorchAlone() {
        GameSession session = session(List.of(torch(),
                        new Building("tower", "RED", BuildingType.TOWER, new Position(4, 4), 450)),
                new Unit("foe", "RED", "MELEE", new Position(3, 2), 45, Direction.LEFT));

        ApplyResult plain = session.apply(new AttackCommand("auto", "RED", "foe", null, null));
        for (int tick = 0; tick < 6; tick++) {
            session.advanceTick();
        }

        assertTrue(plain.accepted());
        assertNull(plain.events().getFirst().targetId());
        assertNotNull(torch(session.state()));
    }

    @Test
    void anAimedHitBreaksATorch() {
        GameSession session = session(List.of(torch()),
                new Unit("foe", "RED", "RANGED", new Position(5, 2), 30, Direction.LEFT));

        ApplyResult aimed = session.apply(new AttackCommand("aim", "RED", "foe", new Position(2, 2)));
        session.advanceTick();
        session.advanceTick();

        assertTrue(aimed.accepted());
        assertNull(torch(session.state()));
    }

    @Test
    void shotsAtAUnitOnATorchHitTheUnit() {
        GameSession session = session(List.of(torch()),
                new Unit("own", "BLUE", "MELEE", new Position(2, 3), 45, Direction.UP),
                new Unit("foe", "RED", "RANGED", new Position(5, 2), 30, Direction.LEFT));

        assertTrue(session.apply(new MoveCommand("onto-torch", "BLUE", "own", Direction.UP)).accepted());
        session.apply(new AttackCommand("shoot", "RED", "foe", new Position(2, 2)));
        session.advanceTick();
        session.advanceTick();

        assertEquals(40, unit(session.state(), "own").hp());
        assertNotNull(torch(session.state()));
    }

    private static Building torch() {
        return new Building("torch", "BLUE", BuildingType.TORCH, new Position(2, 2), 1);
    }

    private static GameSession session(List<Building> buildings, Unit... units) {
        return new GameSession(new MatchSetup(
                "torch-setup", "torch-match", 7, 7, RULES,
                List.of(new Team("BLUE", "Blue", "blue"), new Team("RED", "Red", "red")),
                List.of(units),
                List.of(new Headquarters("hq-blue", "BLUE", new Position(0, 6), 100),
                        new Headquarters("hq-red", "RED", new Position(6, 0), 100)),
                List.of(), new ArrayList<>(buildings)
        ));
    }

    private static Building torch(MatchState state) {
        return state.buildings().stream().filter(building -> building.id().equals("torch")).findFirst().orElse(null);
    }

    private static Unit unit(MatchState state, String id) {
        return state.units().stream().filter(unit -> unit.id().equals(id)).findFirst().orElseThrow();
    }
}
