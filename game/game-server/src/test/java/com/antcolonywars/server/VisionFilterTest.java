package com.antcolonywars.server;

import com.antcolonywars.core.Building;
import com.antcolonywars.core.BuildingType;
import com.antcolonywars.core.Direction;
import com.antcolonywars.core.Headquarters;
import com.antcolonywars.core.MatchState;
import com.antcolonywars.core.MatchStatus;
import com.antcolonywars.core.Position;
import com.antcolonywars.core.ResourceNode;
import com.antcolonywars.core.ResourceType;
import com.antcolonywars.core.Team;
import com.antcolonywars.core.Unit;
import com.antcolonywars.core.UnitType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VisionFilterTest {
    private static final GameProfileProperties.Vision VISION = new GameProfileProperties.Vision(
            10, Map.of(UnitType.WORKER, 7, UnitType.MELEE, 4, UnitType.RANGED, 4, UnitType.SIEGE, 8));
    private static final List<Team> TEAMS = List.of(
            new Team("BLUE", "Blue", "#00f", "NORTH"),
            new Team("GREEN", "Green", "#0f0", "NORTH"),
            new Team("RED", "Red", "#f00", "SOUTH"));

    @Test
    void lightIsACircleAroundTheSource() {
        MatchState state = state(List.of(unit("w", "BLUE", "WORKER", 20, 20, 1)), List.of(), List.of());

        boolean[][] lit = VisionFilter.lit(state, VisionFilter.factionTeams(state, "BLUE"), VISION);

        assertTrue(lit[20][27], "straight line at the radius");
        assertTrue(lit[24][25], "5,4 is inside a radius of 7");
        assertFalse(lit[25][25], "5,5 is outside a radius of 7");
        assertFalse(lit[20][28]);
    }

    @Test
    void wideUnitsLightFromTheirWholeFootprint() {
        MatchState state = state(List.of(unit("s", "BLUE", "SIEGE", 20, 20, 2)), List.of(), List.of());

        boolean[][] lit = VisionFilter.lit(state, VisionFilter.factionTeams(state, "BLUE"), VISION);

        assertTrue(lit[20][29], "eight cells right of the right column");
        assertFalse(lit[20][30]);
        assertTrue(lit[29][20], "eight cells below the bottom row");
    }

    @Test
    void hidesOtherFactionsOutsideTheLightOfTheWholeFaction() {
        MatchState state = state(
                List.of(
                        unit("blue-melee", "BLUE", "MELEE", 2, 2, 1),
                        unit("green-worker", "GREEN", "WORKER", 30, 30, 1),
                        unit("red-near-ally", "RED", "MELEE", 35, 30, 1),
                        unit("red-far", "RED", "MELEE", 2, 30, 1),
                        unit("boss", Team.NEUTRAL_ID, "BOSS", 10, 2, 2)),
                List.of(new Headquarters("red-hq", "RED", new Position(45, 45), 100)),
                List.of(new Building("red-tower", "RED", BuildingType.TOWER, new Position(5, 3), 10, 10, false)));

        VisionFilter.View view = VisionFilter.apply(state, "BLUE", VISION);

        assertEquals(List.of("blue-melee", "green-worker", "red-near-ally"),
                view.state().units().stream().map(Unit::id).toList());
        assertEquals(List.of("red-tower"), view.state().buildings().stream().map(Building::id).toList());
        assertTrue(view.state().headquarters().isEmpty());
        assertTrue(view.hiddenIds().containsAll(List.of("red-far", "boss", "red-hq")));
        assertEquals(java.util.Set.of("far-wood"), view.dimResourceIds());
    }

    private static Unit unit(String id, String team, String type, int x, int y, int size) {
        return new Unit(id, id, team, type, new Position(x, y), 10, Direction.DOWN, size, size, 10, null);
    }

    private static MatchState state(List<Unit> units, List<Headquarters> headquarters, List<Building> buildings) {
        List<ResourceNode> resources = List.of(
                new ResourceNode("near-wood", ResourceType.WOOD, new Position(3, 2), 50),
                new ResourceNode("far-wood", ResourceType.WOOD, new Position(48, 2), 50));
        return new MatchState("m", "s", "r", MatchStatus.RUNNING, null, 1, 1, 1, 50, 50, TEAMS, units, List.of(),
                headquarters, resources, buildings, List.of(), List.of(), List.of());
    }
}
