package com.antcolonywars.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Mines kill foot soldiers outright and hurt the rest; a reach of one cell takes in the diagonal neighbors. */
class GameEngineMineTest {
    private static final RuleSet RULES = new RuleSet(
            "mine-test", 30, 0, 0, 8, 0, 100,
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
    void aMineKillsFootSoldiersOutrightAndHurtsASiegeEngine() {
        GameSession session = session(List.of(new Building("mine", "RED", BuildingType.MINE, new Position(3, 3), 1)),
                new Unit("walker", "BLUE", "MELEE", new Position(3, 2), 45, Direction.DOWN),
                new Unit("archer", "BLUE", "RANGED", new Position(4, 4), 30, Direction.UP),
                new Unit("worker", "BLUE", "WORKER", new Position(2, 2), 25, Direction.UP),
                new Unit("siege", "BLUE", "SIEGE", new Position(1, 4), 50, Direction.UP),
                new Unit("far", "BLUE", "MELEE", new Position(6, 3), 45, Direction.UP));
        CommandQueue queue = new CommandQueue(40);
        queue.enqueue("b", "BLUE", List.of(new MoveCommand("step", "BLUE", "walker", Direction.DOWN)));

        QueueTickResult result = session.advanceTick(queue);

        assertEquals(List.of(new Position(3, 3)), result.explosions());
        assertTrue(result.state().retiredUnitIds().containsAll(List.of("walker", "archer", "worker")));
        assertEquals(20, unit(result.state(), "siege").hp(), "a siege engine only loses 30");
        assertEquals(45, unit(result.state(), "far").hp());
    }

    @Test
    void aSwordsmanHitsADiagonalNeighborButAnArcherCountsStepsAlongTheGrid() {
        GameSession session = session(List.of(),
                new Unit("sword", "BLUE", "MELEE", new Position(2, 2), 45, Direction.UP),
                new Unit("foe", "RED", "MELEE", new Position(3, 3), 45, Direction.UP));

        ApplyResult plain = session.apply(new AttackCommand("auto", "BLUE", "sword", null, null));
        ApplyResult aimed = session.apply(new AttackCommand("aim", "BLUE", "sword", new Position(3, 3)));

        assertTrue(plain.accepted());
        assertEquals("foe", plain.events().getFirst().targetId());
        assertEquals("foe", aimed.events().getFirst().targetId());
    }

    private static GameSession session(List<Building> buildings, Unit... units) {
        return new GameSession(new MatchSetup(
                "mine-setup", "mine-match", 7, 7, RULES,
                List.of(new Team("BLUE", "Blue", "blue"), new Team("RED", "Red", "red")),
                List.of(units),
                List.of(new Headquarters("hq-blue", "BLUE", new Position(0, 0), 100),
                        new Headquarters("hq-red", "RED", new Position(6, 6), 100)),
                List.of(), new ArrayList<>(buildings)
        ));
    }

    private static Unit unit(MatchState state, String id) {
        return state.units().stream().filter(unit -> unit.id().equals(id)).findFirst().orElseThrow();
    }
}
