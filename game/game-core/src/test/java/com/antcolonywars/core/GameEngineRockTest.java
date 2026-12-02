package com.antcolonywars.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Rocks placed by the map script: they block units and shots, and only workers and siege engines break them. */
class GameEngineRockTest {
    /** The balance of game-rules.yml for the units involved: 4 ticks a second, worker hits once a second. */
    private static final RuleSet RULES = new RuleSet(
            "rock-test", 30, 0, 0, 8, 0, 100,
            Map.of(
                    UnitType.WORKER, new RuleSet.UnitStats(25, 3, 1, 0, 0, 1, 2, 4, 1, 1),
                    UnitType.MELEE, new RuleSet.UnitStats(45, 6, 1, 0, 0, 1, 2, 4, 1, 1),
                    UnitType.RANGED, new RuleSet.UnitStats(30, 5, 4, 0, 0, 1, 2, 5, 1, 1),
                    UnitType.SIEGE, new RuleSet.UnitStats(50, 12, 6, 0, 0, 2, 4, 10, 1, 2),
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
            new RuleSet.TowerStats(6, 5, 4), new RuleSet.CommandLimits(40, 256), null, 4, 3
    );

    @Test
    void aWorkerBreaksARockWithTwoHitsAndIsFreeAfterTwoSeconds() {
        GameSession session = session(new Unit("w", "BLUE", "WORKER", new Position(1, 2), 25, Direction.RIGHT));
        CommandQueue queue = new CommandQueue(40);
        queue.enqueue("b", "BLUE", List.of(
                new AttackCommand("hit-1", "BLUE", "w", Direction.RIGHT),
                new AttackCommand("hit-2", "BLUE", "w", Direction.RIGHT),
                new MoveCommand("step", "BLUE", "w", Direction.RIGHT)
        ));

        session.advanceTick(queue);
        assertEquals(3, rock(session.state()).hp(), "one hit takes half its health");
        int ticks = 1;
        while (rock(session.state()) != null) {
            session.advanceTick(queue);
            ticks++;
        }
        assertEquals(5, ticks, "the second hit lands one second after the first");
        while (unit(session.state(), "w").position().x() == 1) {
            session.advanceTick(queue);
            ticks++;
        }
        assertEquals(9, ticks, "the worker steps into the cell on the first tick after its two seconds of work");
        assertEquals(new Position(2, 2), unit(session.state(), "w").position());
    }

    @Test
    void oneSiegeBoltBreaksARockAndItDropsNothing() {
        GameSession session = session(new Unit("s", "s", "BLUE", "SIEGE", new Position(4, 2), 50, Direction.LEFT, 2, 2));
        Team before = team(session.state(), "BLUE");

        ApplyResult aimed = session.apply(new AttackCommand("bolt", "BLUE", "s", new Position(2, 2)));
        session.advanceTick();

        assertTrue(aimed.accepted());
        assertNull(rock(session.state()));
        assertEquals(before, team(session.state(), "BLUE"));
        assertTrue(session.state().resourceNodes().isEmpty());
    }

    @Test
    void fightersCannotAimAtARock() {
        GameSession session = session(
                new Unit("m", "BLUE", "MELEE", new Position(1, 2), 45, Direction.RIGHT),
                new Unit("r", "BLUE", "RANGED", new Position(2, 4), 30, Direction.UP)
        );

        assertEquals(ErrorCode.ROCK_NEEDS_WORKER_OR_SIEGE,
                session.apply(new AttackCommand("melee", "BLUE", "m", Direction.RIGHT)).error());
        assertEquals(ErrorCode.ROCK_NEEDS_WORKER_OR_SIEGE,
                session.apply(new AttackCommand("ranged", "BLUE", "r", new Position(2, 2))).error());
        assertEquals(6, rock(session.state()).hp());
    }

    @Test
    void aWorkersPlainHitFindsTheRockButOtherUnitsLeaveIt() {
        GameSession session = session(
                new Unit("w", "BLUE", "WORKER", new Position(1, 2), 25, Direction.RIGHT),
                new Unit("s", "s", "BLUE", "SIEGE", new Position(4, 2), 50, Direction.LEFT, 2, 2));

        ApplyResult worker = session.apply(new AttackCommand("auto-w", "BLUE", "w", null, null));
        ApplyResult siege = session.apply(new AttackCommand("auto-s", "BLUE", "s", null, null));
        session.advanceTick();

        assertEquals("rock", worker.events().getFirst().targetId());
        assertNotEquals("rock", siege.events().getFirst().targetId());
        assertEquals(3, rock(session.state()).hp());
    }

    @Test
    void aRockStopsShotsAimedPastItWithoutTakingDamage() {
        GameSession session = session(
                new Unit("r", "BLUE", "RANGED", new Position(0, 2), 30, Direction.RIGHT),
                new Unit("red", "RED", "MELEE", new Position(4, 2), 45, Direction.LEFT)
        );

        ApplyResult aimed = session.apply(new AttackCommand("past", "BLUE", "r", new Position(4, 2)));
        session.advanceTick();
        session.advanceTick();

        assertTrue(aimed.accepted());
        assertEquals(45, unit(session.state(), "red").hp());
        assertEquals(6, rock(session.state()).hp());
        assertTrue(session.state().projectiles().isEmpty());
    }

    @Test
    void aRockBlocksTheWayUntilItBreaksAndCannotBeBuilt() {
        GameSession session = session(new Unit("w", "BLUE", "WORKER", new Position(1, 2), 25, Direction.RIGHT));

        assertEquals(ErrorCode.CELL_OCCUPIED,
                session.apply(new MoveCommand("blocked", "BLUE", "w", Direction.RIGHT)).error());
        assertEquals(ErrorCode.BUILDING_TYPE_UNSUPPORTED, session.apply(new BuildCommand(
                "build", "BLUE", "w", "my-rock", BuildingType.ROCK, Direction.UP)).error());
        session.apply(new AttackCommand("hit-1", "BLUE", "w", Direction.RIGHT));
        session.advanceTick();
        session.apply(new AttackCommand("hit-2", "BLUE", "w", Direction.RIGHT));
        session.advanceTick();

        assertNull(rock(session.state()));
        assertTrue(session.apply(new MoveCommand("through", "BLUE", "w", Direction.RIGHT)).accepted());
    }

    @Test
    void towersAndMinesLeaveRocksAlone() {
        List<Building> buildings = List.of(
                new Building("tower", "RED", BuildingType.TOWER, new Position(2, 4), 450),
                new Building("mine", "RED", BuildingType.MINE, new Position(2, 1), 1)
        );
        GameSession session = new GameSession(setup(buildings,
                new Unit("w", "BLUE", "WORKER", new Position(1, 1), 25, Direction.RIGHT)));

        for (int tick = 0; tick < 8; tick++) {
            session.advanceTick();
        }
        session.apply(new MoveCommand("onto-mine", "BLUE", "w", Direction.RIGHT));

        assertEquals(6, rock(session.state()).hp());
    }

    private static GameSession session(Unit... units) {
        return new GameSession(setup(List.of(), units));
    }

    private static MatchSetup setup(List<Building> extra, Unit... units) {
        List<Building> buildings = new ArrayList<>(extra);
        buildings.add(new Building("rock", Team.NEUTRAL_ID, BuildingType.ROCK, new Position(2, 2), 6));
        return new MatchSetup(
                "rock-setup", "rock-match", 7, 7, RULES,
                List.of(new Team("BLUE", "Blue", "blue"), new Team("RED", "Red", "red"),
                        new Team(Team.NEUTRAL_ID, "Neutral", "#999", Team.NEUTRAL_ID)),
                List.of(units),
                List.of(new Headquarters("hq-blue", "BLUE", new Position(0, 6), 100),
                        new Headquarters("hq-red", "RED", new Position(6, 0), 100)),
                List.of(), buildings
        );
    }

    private static Building rock(MatchState state) {
        return state.buildings().stream().filter(building -> building.id().equals("rock")).findFirst().orElse(null);
    }

    private static Unit unit(MatchState state, String id) {
        return state.units().stream().filter(unit -> unit.id().equals(id)).findFirst().orElseThrow();
    }

    private static Team team(MatchState state, String id) {
        return state.teams().stream().filter(team -> team.id().equals(id)).findFirst().orElseThrow();
    }

    @Test
    void theTestRulesMatchTheRockRules() {
        assertEquals(6, RULES.building(BuildingType.ROCK).hp());
        assertFalse(RULES.buildingCost(BuildingType.ROCK).wood() > 0);
    }
}
