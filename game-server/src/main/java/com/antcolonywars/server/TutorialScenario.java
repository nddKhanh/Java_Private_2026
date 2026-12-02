package com.antcolonywars.server;

import com.antcolonywars.core.Building;
import com.antcolonywars.core.BuildingType;
import com.antcolonywars.core.Direction;
import com.antcolonywars.core.Headquarters;
import com.antcolonywars.core.MatchSetup;
import com.antcolonywars.core.Position;
import com.antcolonywars.core.ResourceNode;
import com.antcolonywars.core.ResourceType;
import com.antcolonywars.core.RuleSet;
import com.antcolonywars.core.Team;
import com.antcolonywars.core.Unit;
import com.antcolonywars.core.UnitType;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The tutorial level read from {@code tutorial/tutorial.json}: the full map, the rule changes that make it easier,
 * the enemy groups and the steps.
 * The map is built as is, without the starter pack, so the player starts with the headquarters alone.
 */
public record TutorialScenario(
        String version,
        int size,
        List<String> terrain,
        Map<String, Object> rules,
        Side player,
        Side enemy,
        Map<String, Group> groups,
        List<Resource> resources,
        List<Boss> bosses,
        List<Rock> rocks,
        List<Step> steps
) {
    public static final String PLAYER_TEAM = "TEAM_1";
    public static final String ENEMY_TEAM = "TEAM_2";
    public static final String RESOURCE = "tutorial/tutorial.json";

    public TutorialScenario {
        rules = rules == null ? Map.of() : rules;
        groups = groups == null ? Map.of() : Map.copyOf(groups);
        resources = resources == null ? List.of() : List.copyOf(resources);
        bosses = bosses == null ? List.of() : List.copyOf(bosses);
        rocks = rocks == null ? List.of() : List.copyOf(rocks);
        steps = List.copyOf(steps);
        if (steps.isEmpty()) {
            throw new IllegalArgumentException("A tutorial needs at least one step");
        }
    }

    public static TutorialScenario load(ObjectMapper objectMapper) {
        try (InputStream input = TutorialScenario.class.getClassLoader().getResourceAsStream(RESOURCE)) {
            if (input == null) {
                throw new IllegalStateException("Missing " + RESOURCE);
            }
            return objectMapper.readValue(input, TutorialScenario.class);
        } catch (IOException exception) {
            throw new IllegalStateException("Unreadable " + RESOURCE, exception);
        }
    }

    /** The server rules with this level's changes laid over them. */
    public RuleSet ruleSet(ObjectMapper objectMapper, GameProfileProperties.Rules base, int tickMillis) {
        Map<String, Object> merged = objectMapper.convertValue(base, new TypeReference<LinkedHashMap<String, Object>>() {
        });
        merge(merged, rules);
        merged.put("version", version);
        return objectMapper.convertValue(merged, GameProfileProperties.Rules.class).toRuleSet(tickMillis);
    }

    @SuppressWarnings("unchecked")
    private static void merge(Map<String, Object> target, Map<String, Object> changes) {
        changes.forEach((key, value) -> {
            if (value instanceof Map<?, ?> nested && target.get(key) instanceof Map<?, ?> current) {
                Map<String, Object> copy = new LinkedHashMap<>((Map<String, Object>) current);
                merge(copy, (Map<String, Object>) nested);
                target.put(key, copy);
            } else {
                target.put(key, value);
            }
        });
    }

    public MatchSetup setup(String matchId, RuleSet rules) {
        List<Team> teams = new ArrayList<>(List.of(
                new Team(PLAYER_TEAM, "Đội của bạn", "#2563eb", "FACTION_1"),
                new Team(ENEMY_TEAM, "Phe địch", "#dc2626", "FACTION_2")
        ));
        List<Headquarters> headquarters = List.of(
                new Headquarters(player.hq().id(), PLAYER_TEAM, player.hq().position(), rules.headquartersHp()),
                new Headquarters(enemy.hq().id(), ENEMY_TEAM, enemy.hq().position(), rules.headquartersHp())
        );
        List<Unit> units = new ArrayList<>();
        for (Side side : List.of(player, enemy)) {
            String teamId = side == player ? PLAYER_TEAM : ENEMY_TEAM;
            for (Piece unit : side.units()) {
                RuleSet.UnitStats stats = rules.unit(unit.type());
                units.add(new Unit(
                        unit.id(), unit.id(), teamId, unit.type(), unit.position(), stats.hp(),
                        side == player ? Direction.RIGHT : Direction.LEFT, stats.size(), stats.size()
                ));
            }
        }
        RuleSet.UnitStats bossStats = rules.unit(UnitType.BOSS);
        for (Boss boss : bosses) {
            Position position = new Position(boss.x(), boss.y());
            units.add(new Unit(
                    boss.id(), "Trùm hang", Team.NEUTRAL_ID, UnitType.BOSS.name(), position, bossStats.hp(),
                    Direction.LEFT, bossStats.size(), bossStats.size(), bossStats.hp(), position
            ));
        }
        if (!bosses.isEmpty() || !rocks.isEmpty()) {
            // Bosses side with the enemy so they never chase the enemy's units waiting in the dark.
            teams.add(new Team(Team.NEUTRAL_ID, "Trung lập", "#9ca3af", "FACTION_2"));
        }
        List<Building> buildings = new ArrayList<>();
        for (Side side : List.of(player, enemy)) {
            String teamId = side == player ? PLAYER_TEAM : ENEMY_TEAM;
            for (Piece building : side.buildings()) {
                BuildingType type = BuildingType.valueOf(building.type());
                buildings.add(new Building(building.id(), teamId, type, building.position(), rules.building(type).hp()));
            }
        }
        for (Rock rock : rocks) {
            buildings.add(new Building(rock.id(), Team.NEUTRAL_ID, BuildingType.ROCK,
                    new Position(rock.x(), rock.y()), rules.building(BuildingType.ROCK).hp()));
        }
        List<ResourceNode> nodes = resources.stream()
                .map(node -> new ResourceNode(node.id(), ResourceType.valueOf(node.type()),
                        new Position(node.x(), node.y()), node.amount()))
                .toList();
        return new MatchSetup(
                "tutorial-" + version, matchId, size, size, rules, teams, units, headquarters, nodes, buildings,
                terrain
        );
    }

    /** Headquarters, units and buildings of one side. */
    public record Side(Piece hq, List<Piece> units, List<Piece> buildings) {
        public Side {
            units = units == null ? List.of() : List.copyOf(units);
            buildings = buildings == null ? List.of() : List.copyOf(buildings);
        }
    }

    /** group names the enemy group a unit belongs to; only units of an active group act. */
    public record Piece(String id, String type, int x, int y, String group) {
        public Position position() {
            return new Position(x, y);
        }
    }

    /**
     * assault: walks toward the player's nearest unit, building or headquarters and attacks it;
     * guard: stays and attacks whatever comes in range. active: acts from the start.
     * maxKills: once the group has killed this many of the player's units it stops attacking and stands still,
     * so it never wipes out the player's army; 0 has no limit.
     */
    public record Group(String behavior, boolean active, int maxKills) {
        public boolean assault() {
            return "assault".equals(behavior);
        }
    }

    public record Resource(String id, String type, int x, int y, int amount) {
    }

    /** Top-left cell of a 2x2 boss. */
    public record Boss(String id, int x, int y) {
    }

    /** A breakable rock. */
    public record Rock(String id, int x, int y) {
    }

    public record Area(int x, int y, int w, int h) {
        public boolean contains(int cellX, int cellY) {
            return cellX >= x && cellY >= y && cellX < x + w && cellY < y + h;
        }
    }

    public record Cell(int x, int y) {
    }

    /** Resources given when a step starts. */
    public record Grant(int wood, int meat, int sulfur) {
    }

    /**
     * mode "code": the match waits until the player runs code; "continue": until the player presses Continue.
     * view is the part of the map that is open; guide names the calls of the in-match guide the step uses;
     * checks names what the page confirms before it lets the player continue, such as "desktop" for Desktop running;
     * ui names page controls to make blink, such as "run-code" for the Run button;
     * activate turns enemy groups on; done is null for a step that ends as soon as the player continues.
     */
    public record Step(
            String id,
            String title,
            String message,
            String example,
            String hint,
            String mode,
            Area view,
            Cell arrow,
            List<String> highlight,
            List<String> guide,
            List<String> checks,
            List<String> ui,
            List<String> activate,
            Grant grant,
            TutorialCondition done,
            /** Goes on to the next step once the player stops while every target still to destroy is in the dark. */
            boolean hiddenNext
    ) {
        public Step {
            highlight = highlight == null ? List.of() : List.copyOf(highlight);
            guide = guide == null ? List.of() : List.copyOf(guide);
            checks = checks == null ? List.of() : List.copyOf(checks);
            ui = ui == null ? List.of() : List.copyOf(ui);
            activate = activate == null ? List.of() : List.copyOf(activate);
            mode = mode == null ? "code" : mode;
        }

        public boolean waitsForCode() {
            return "code".equals(mode);
        }
    }
}
