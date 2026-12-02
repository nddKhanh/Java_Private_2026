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
            10, 10, Map.of(BuildingType.TOWER, 12), Map.of(UnitType.WORKER, 7, UnitType.MELEE, 4, UnitType.RANGED, 4, UnitType.SIEGE, 8));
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
    void towersSeeTwelveCellsHeadquartersAndTorchesTenAndTorchesCastNoShadow() {
        MatchState state = state(List.of(),
                List.of(new Headquarters("hq", "BLUE", new Position(10, 30), 100)),
                List.of(new Building("tower", "BLUE", BuildingType.TOWER, new Position(30, 45), 450),
                        new Building("torch", "BLUE", BuildingType.TORCH, new Position(10, 10), 1),
                        new Building("red-torch", "RED", BuildingType.TORCH, new Position(31, 30), 1),
                        new Building("own-light", "BLUE", BuildingType.TORCH, new Position(35, 30), 1)));

        boolean[][] lit = VisionFilter.lit(state, VisionFilter.factionTeams(state, "BLUE"), VISION);

        assertTrue(lit[45][42], "a tower sees 12 cells");
        assertFalse(lit[45][43]);
        assertTrue(lit[30][20], "a headquarters sees 10 cells");
        assertFalse(lit[30][21]);
        assertTrue(lit[10][20], "a torch sees 10 cells");
        assertFalse(lit[10][21]);
        assertTrue(lit[30][27], "light passes an enemy torch to the cell behind it");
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

    @Test
    void matchesTheSharedLightCasesOfThePage() throws java.io.IOException {
        com.fasterxml.jackson.databind.JsonNode cases = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(java.nio.file.Path.of("..", "game-web", "tests", "fixtures", "light-cases.json").toFile())
                .path("cases");
        assertFalse(cases.isEmpty());
        for (com.fasterxml.jackson.databind.JsonNode lightCase : cases) {
            List<String> map = new java.util.ArrayList<>();
            lightCase.path("map").forEach(row -> map.add(row.asText()));
            int height = map.size();
            int width = map.get(0).length();
            boolean[][] blocked = new boolean[height][width];
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    blocked[y][x] = map.get(y).charAt(x) == '#';
                }
            }
            boolean[][] lit = new boolean[height][width];
            for (com.fasterxml.jackson.databind.JsonNode source : lightCase.path("sources")) {
                Sightlines.light(lit, blocked, source.path("x").asInt(), source.path("y").asInt(),
                        source.path("w").asInt(), source.path("h").asInt(), source.path("radius").asInt());
            }
            List<String> rows = new java.util.ArrayList<>();
            for (boolean[] row : lit) {
                StringBuilder text = new StringBuilder();
                for (boolean cell : row) {
                    text.append(cell ? 'o' : '.');
                }
                rows.add(text.toString());
            }
            List<String> expected = new java.util.ArrayList<>();
            lightCase.path("lit").forEach(row -> expected.add(row.asText()));
            assertEquals(expected, rows, lightCase.path("name").asText());
        }
    }

    @Test
    void anEnemyBehindAWallStaysHiddenAndTheWallItselfIsSeen() {
        List<String> terrain = new java.util.ArrayList<>();
        for (int y = 0; y < 50; y++) {
            terrain.add(y >= 15 && y <= 25 ? ".".repeat(23) + "#" + ".".repeat(26) : ".".repeat(50));
        }
        MatchState open = state(
                List.of(unit("w", "BLUE", "WORKER", 20, 20, 1), unit("red", "RED", "MELEE", 25, 20, 1)),
                List.of(), List.of());
        MatchState walled = new MatchState(open.matchId(), open.setupId(), open.rulesVersion(), open.status(),
                open.winnerTeamId(), open.revision(), open.eventSequence(), open.simulationTick(), open.mapWidth(),
                open.mapHeight(), open.teams(), open.units(), open.retiredUnitIds(), open.headquarters(),
                open.resourceNodes(), open.buildings(), open.projectiles(), open.processedCommandIds(), terrain);

        assertFalse(VisionFilter.apply(open, "BLUE", VISION).hiddenIds().contains("red"));
        VisionFilter.View view = VisionFilter.apply(walled, "BLUE", VISION);
        assertTrue(view.hiddenIds().contains("red"));
        assertTrue(view.lit()[20][23], "the wall facing the worker is lit");
        assertFalse(view.lit()[20][24], "the cell behind it is dark");
    }

    @Test
    void anEnemyBuildingBlocksLightButIsSeenItself() {
        MatchState state = state(
                List.of(unit("w", "BLUE", "WORKER", 20, 20, 1), unit("red", "RED", "MELEE", 24, 20, 1)),
                List.of(),
                List.of(new Building("red-wall", "RED", BuildingType.WALL, new Position(22, 20), 10, 10, true)));

        VisionFilter.View view = VisionFilter.apply(state, "BLUE", VISION);

        assertEquals(List.of("red-wall"), view.state().buildings().stream().map(Building::id).toList());
        assertTrue(view.hiddenIds().contains("red"));
    }

    @Test
    void litCellsAreSentAsAlternatingRuns() {
        assertEquals(List.of(1, 2, 3, 1), VisionFilter.runs(new boolean[][] {{false, true, true}, {false, false, false, true}}));
        assertEquals(List.of(0, 2), VisionFilter.runs(new boolean[][] {{true, true}}));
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
