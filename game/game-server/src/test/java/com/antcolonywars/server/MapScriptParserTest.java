package com.antcolonywars.server;

import com.antcolonywars.core.Building;
import com.antcolonywars.core.BuildingType;
import com.antcolonywars.core.MatchSetup;
import com.antcolonywars.core.StarterPack;
import com.antcolonywars.core.Team;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MapScriptParserTest {
    private MatchSetup template;
    private MapScriptParser parser;

    @BeforeEach
    void setUp() throws IOException {
        var sources = new YamlPropertySourceLoader().load("rules", new ClassPathResource("game-rules.yml"));
        GameProfileProperties.Rules rules = new Binder(ConfigurationPropertySources.from(sources))
                .bind("game.profile.rules", GameProfileProperties.Rules.class)
                .get();
        template = new MatchSetup("template", "template", 10, 10, rules.toRuleSet(250),
                List.of(), List.of(), List.of());
        parser = new MapScriptParser(new ObjectMapper(), template, StarterPack.empty());
    }

    @Test
    void rocksBelongToTheNeutralTeamWithTheirRuleHealth() {
        MatchSetup setup = parser.parse("ROCKS", """
                {"map": "12x12", "teams": 2, "accountsPerTeam": 1, "rocks": [{"x": 5, "y": 5}, {"x": 6, "y": 5}]}
                """).setup();

        List<Building> rocks = setup.buildings().stream().filter(b -> b.type() == BuildingType.ROCK).toList();
        assertEquals(List.of("rock-1", "rock-2"), rocks.stream().map(Building::id).toList());
        assertTrue(rocks.stream().allMatch(rock -> rock.teamId().equals(Team.NEUTRAL_ID) && rock.hp() == 6));
        assertTrue(setup.teams().stream().anyMatch(team -> team.id().equals(Team.NEUTRAL_ID)));
    }

    @Test
    void theNeutralTeamOnlyComesWithRocksOrBosses() {
        MatchSetup setup = parser.parse("PLAIN", """
                {"map": "12x12", "teams": 2, "accountsPerTeam": 1}
                """).setup();

        assertFalse(setup.teams().stream().anyMatch(team -> team.id().equals(Team.NEUTRAL_ID)));
    }

    @Test
    void shuffledHeadquartersFollowTheMatchCode() {
        StringBuilder spots = new StringBuilder();
        for (int team = 1; team <= 10; team++) {
            spots.append(team == 1 ? "" : ",").append("{\"team\": ").append(team).append(", \"x\": ")
                    .append(team * 2).append(", \"y\": 3}");
        }
        String script = """
                {"map": "30x30", "teams": 10, "accountsPerTeam": 1, "shuffleHeadquarters": true,
                 "headquarters": [%s]}
                """.formatted(spots);

        List<String> first = owners(parser.parse("AAA111", script).setup());
        List<String> again = owners(parser.parse("AAA111", script).setup());
        List<String> other = owners(parser.parse("BBB222", script).setup());
        List<String> plain = owners(parser.parse("AAA111", script.replace("true", "false")).setup());

        assertEquals(first, again, "the same match deals the same spots after a restart");
        assertFalse(first.equals(other), "another match deals them differently");
        assertEquals(10, new java.util.HashSet<>(first).size());
        assertEquals(List.of("TEAM_1", "TEAM_2", "TEAM_3", "TEAM_4", "TEAM_5", "TEAM_6", "TEAM_7", "TEAM_8",
                "TEAM_9", "TEAM_10"), plain);
        MatchSetup shuffled = parser.parse("AAA111", script).setup();
        assertTrue(shuffled.headquarters().stream()
                .allMatch(hq -> hq.id().equals("hq-" + hq.teamId().substring("TEAM_".length()))));
    }

    @Test
    void mapsGoUpTo300Cells() {
        assertEquals(300, parser.parse("BIG", """
                {"map": "300x300", "teams": 2, "accountsPerTeam": 1}
                """).setup().mapWidth());
        assertThrows(ApiException.class, () -> parser.parse("HUGE", """
                {"map": "301x301", "teams": 2, "accountsPerTeam": 1}
                """));
    }

    @Test
    void theDeepCavePresetLoadsWithTheRealStarterPack() throws IOException {
        var sources = new YamlPropertySourceLoader().load("app", new ClassPathResource("application.yml"));
        StarterPack starterPack = new Binder(ConfigurationPropertySources.from(sources))
                .bind("game.profile.starter-pack", StarterPack.class)
                .get();
        MapScriptParser real = new MapScriptParser(new ObjectMapper(), template, starterPack);
        String script = java.nio.file.Files.readString(
                java.nio.file.Path.of("..", "game-web", "src", "maps", "hang-sau.json"));

        MatchSetup setup = real.parse("CAVE01", script).setup();

        assertEquals(200, setup.mapWidth());
        assertEquals(10, setup.headquarters().size());
        assertTrue(setup.buildings().stream().filter(b -> b.type() == BuildingType.ROCK).count() > 20);
        assertTrue(setup.units().stream().filter(unit -> unit.type().equals("BOSS")).count() >= 3);
        assertFalse(owners(setup).equals(owners(real.parse("CAVE02", script).setup())));
    }

    @Test
    void shufflingKeepsAlliesOnTheSpotsGroupedForThem() {
        StringBuilder spots = new StringBuilder();
        for (int team = 1; team <= 10; team++) {
            spots.append(team == 1 ? "" : ",").append("{\"team\": ").append(team).append(", \"x\": ")
                    .append(team * 2).append(", \"y\": 3}");
        }
        String script = """
                {"map": "30x30", "teams": 10, "accountsPerTeam": 1, "shuffleHeadquarters": true,
                 "factions": ["A", "A", "B", "B", "C", "C", "D", "D", "E", "E"], "headquarters": [%s]}
                """.formatted(spots);

        for (String code : List.of("AAA111", "BBB222", "CCC333", "DDD444")) {
            MatchSetup setup = parser.parse(code, script).setup();
            List<String> owners = owners(setup);
            for (int pair = 0; pair < 5; pair++) {
                String first = owners.get(pair * 2);
                String second = owners.get(pair * 2 + 1);
                assertEquals(faction(setup, first), faction(setup, second), "spots " + pair + " hold allies in " + code);
            }
        }
    }

    @Test
    void everyTeamMayBeItsOwnFaction() {
        MatchSetup setup = parser.parse("FFA", """
                {"map": "30x30", "teams": 3, "accountsPerTeam": 1, "factions": ["A", "B", "C"]}
                """).setup();

        assertEquals(3, setup.teams().stream().map(Team::factionId).distinct().count());
        assertThrows(ApiException.class, () -> parser.parse("ONE", """
                {"map": "30x30", "teams": 2, "accountsPerTeam": 1, "factions": ["A", "A"]}
                """));
    }

    @Test
    void theHundredCellPresetsLoadWithTheirFactions() throws IOException {
        var sources = new YamlPropertySourceLoader().load("app", new ClassPathResource("application.yml"));
        StarterPack starterPack = new Binder(ConfigurationPropertySources.from(sources))
                .bind("game.profile.starter-pack", StarterPack.class)
                .get();
        MapScriptParser real = new MapScriptParser(new ObjectMapper(), template, starterPack);
        for (var preset : java.util.Map.of("hang-tu-do.json", 10L, "hang-dong-minh.json", 5L).entrySet()) {
            String script = java.nio.file.Files.readString(
                    java.nio.file.Path.of("..", "game-web", "src", "maps", preset.getKey()));

            MatchSetup setup = real.parse("CAVE03", script).setup();

            assertEquals(100, setup.mapWidth(), preset.getKey());
            assertEquals(preset.getValue(), setup.teams().stream().filter(team -> !team.id().equals(Team.NEUTRAL_ID))
                    .map(Team::factionId).distinct().count(), preset.getKey());
        }
    }

    private static String faction(MatchSetup setup, String teamId) {
        return setup.teams().stream().filter(team -> team.id().equals(teamId)).findFirst().orElseThrow().factionId();
    }

    /** Team of the headquarters at each spot, in the order the script lists the spots. */
    private static List<String> owners(MatchSetup setup) {
        return setup.headquarters().stream()
                .sorted(java.util.Comparator.comparingInt(hq -> hq.position().x()))
                .map(hq -> hq.teamId())
                .toList();
    }

    @Test
    void aRockCannotShareACellOrStandOnBlockedGround() {
        assertThrows(ApiException.class, () -> parser.parse("SHARED", """
                {"map": "12x12", "teams": 2, "accountsPerTeam": 1, "rocks": [{"x": 5, "y": 5}, {"x": 5, "y": 5}]}
                """));
        String terrain = "\"" + "#" + ".".repeat(11) + "\"" + (",\"" + ".".repeat(12) + "\"").repeat(11);
        assertThrows(ApiException.class, () -> parser.parse("WALL", """
                {"map": "12x12", "teams": 2, "accountsPerTeam": 1, "terrain": [%s], "rocks": [{"x": 0, "y": 0}]}
                """.formatted(terrain)));
    }
}
