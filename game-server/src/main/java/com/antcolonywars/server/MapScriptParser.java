package com.antcolonywars.server;

import com.antcolonywars.core.Building;
import com.antcolonywars.core.BuildingType;
import com.antcolonywars.core.Direction;
import com.antcolonywars.core.Headquarters;
import com.antcolonywars.core.HeadquartersLayout;
import com.antcolonywars.core.MatchSetup;
import com.antcolonywars.core.MatchFactory;
import com.antcolonywars.core.Position;
import com.antcolonywars.core.ResourceNode;
import com.antcolonywars.core.ResourceType;
import com.antcolonywars.core.RuleSet;
import com.antcolonywars.core.StarterPack;
import com.antcolonywars.core.Team;
import com.antcolonywars.core.Terrain;
import com.antcolonywars.core.Unit;
import com.antcolonywars.core.UnitType;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public final class MapScriptParser {
    private static final Pattern MAP_PATTERN = Pattern.compile("(\\d+)[xX](\\d+)");
    /** Largest side of a map script: a 300×300 cave still sends and draws quickly enough. */
    private static final int MAX_SIZE = 300;
    /** What a mine holds when the script gives no amount. */
    static final int CELL_AMOUNT = 80;
    /** Sulfur is dug for mines and torches only, so its mines hold more. */
    static final int SULFUR_CELL_AMOUNT = 160;
    private static final List<String> COLORS = List.of(
            "#2563eb", "#dc2626", "#16a34a", "#ca8a04", "#c026d3",
            "#06b6d4", "#ea580c", "#0d9488", "#7f1d1d", "#1e3a8a"
    );

    private final ObjectMapper objectMapper;
    private final MatchSetup template;
    private final StarterPack starterPack;

    public MapScriptParser(ObjectMapper objectMapper, MatchSetup template, StarterPack starterPack) {
        this.objectMapper = objectMapper;
        this.template = template;
        this.starterPack = starterPack;
    }

    public ParsedMap parse(String matchCode, String source) {
        MapScript script;
        try {
            script = objectMapper.readValue(source == null ? "" : source, MapScript.class);
        } catch (JsonProcessingException exception) {
            throw invalid("Map script must be valid JSON");
        }
        Matcher matcher = MAP_PATTERN.matcher(text(script.map()));
        if (!matcher.matches() || !matcher.group(1).equals(matcher.group(2))) {
            throw invalid("map must use the square format nxn, for example 12x12");
        }
        int size = Integer.parseInt(matcher.group(1));
        int teamCount = value(script.teams());
        int accountsPerTeam = value(script.accountsPerTeam());
        if (size < 6 || size > MAX_SIZE) {
            throw invalid("Map size must be between 6x6 and " + MAX_SIZE + "x" + MAX_SIZE);
        }
        if (teamCount < 2 || teamCount > 10) {
            throw invalid("teams must be between 2 and 10");
        }
        if (accountsPerTeam < 1 || accountsPerTeam > 5) {
            throw invalid("accountsPerTeam must be between 1 and 5");
        }

        List<Team> teams = new ArrayList<>();
        for (int index = 1; index <= teamCount; index++) {
            String factionId = text(script.factions() == null || script.factions().size() != teamCount
                    ? null : script.factions().get(index - 1));
            if (factionId.isBlank()) {
                factionId = index <= (teamCount + 1) / 2 ? "FACTION_1" : "FACTION_2";
            }
            teams.add(new Team(teamId(index), "Team " + index, COLORS.get(index - 1), factionId));
        }
        if (teams.stream().map(Team::factionId).distinct().count() < 2) {
            throw invalid("teams must belong to at least two factions");
        }
        if (teams.stream().anyMatch(team -> Team.NEUTRAL_ID.equals(team.factionId()))) {
            throw invalid("the neutral faction is kept for bosses and rocks");
        }

        List<String> terrain = list(script.terrain());
        try {
            Terrain.validate(terrain, size, size);
        } catch (IllegalArgumentException exception) {
            throw invalid(exception.getMessage());
        }

        RuleSet rules = template.rules();
        Set<String> occupied = new HashSet<>();
        List<Headquarters> headquarters = new ArrayList<>();
        if (list(script.headquarters()).isEmpty()) {
            headquarters.addAll(HeadquartersLayout.place(
                    teams, size, size, rules.headquartersHp(), team -> "hq-" + teamNumber(team.id())
            ));
            headquarters.forEach(hq -> occupied.add(hq.position().x() + ":" + hq.position().y()));
        } else {
            Set<Integer> headquartersTeams = new HashSet<>();
            List<Integer> owners = new ArrayList<>();
            for (HeadquartersSpec spec : script.headquarters()) {
                validateTeam(spec.team(), teamCount);
                if (!headquartersTeams.add(spec.team())) {
                    throw invalid("Each team must have exactly one headquarters");
                }
                owners.add(spec.team());
            }
            boolean shuffled = Boolean.TRUE.equals(script.shuffleHeadquarters());
            if (shuffled) {
                // Seeded by the match code: every match deals the spots out differently, and parsing the same
                // match again after a restart deals them out the same way.
                owners = shuffleByFaction(owners, teams, new java.util.Random(matchCode.hashCode()));
            }
            int hqIndex = 0;
            for (HeadquartersSpec spec : script.headquarters()) {
                int team = owners.get(hqIndex++);
                Position position = position(spec.x(), spec.y(), size, occupied);
                headquarters.add(new Headquarters(
                        "hq-" + (shuffled ? team : hqIndex), teamId(team), position, rules.headquartersHp()
                ));
            }
            if (headquartersTeams.size() != teamCount) {
                throw invalid("headquarters must contain one entry for every team, or be left out");
            }
        }

        List<Unit> units = new ArrayList<>();
        int unitIndex = 0;
        for (UnitSpec spec : list(script.units())) {
            validateTeam(spec.team(), teamCount);
            Position position = position(spec.x(), spec.y(), size, occupied);
            String type = text(spec.type()).isBlank()
                    ? UnitType.WORKER.name()
                    : text(spec.type()).toUpperCase(Locale.ROOT);
            try {
                if (UnitType.valueOf(type) == UnitType.BOSS) {
                    throw invalid("Place bosses in the bosses list");
                }
            } catch (IllegalArgumentException exception) {
                throw invalid("Unsupported unit type: " + type);
            }
            Direction facing = position.x() < size / 2 ? Direction.RIGHT : Direction.LEFT;
            RuleSet.UnitStats stats = rules.unit(type);
            units.add(new Unit(
                    "unit-" + (++unitIndex), "Unit " + unitIndex, teamId(spec.team()), type, position,
                    stats.hp(), facing, stats.size(), stats.size()
            ));
        }

        int bossIndex = 0;
        for (PositionSpec spec : list(script.bosses())) {
            RuleSet.UnitStats stats = rules.unit(UnitType.BOSS);
            Position position = new Position(spec.x(), spec.y());
            for (int dy = 0; dy < stats.size(); dy++) {
                for (int dx = 0; dx < stats.size(); dx++) {
                    position(spec.x() + dx, spec.y() + dy, size, occupied);
                }
            }
            units.add(new Unit(
                    "boss-" + (++bossIndex), "Boss " + bossIndex, Team.NEUTRAL_ID, UnitType.BOSS.name(), position,
                    stats.hp(), Direction.LEFT, stats.size(), stats.size(), stats.hp(), position
            ));
        }
        List<Building> buildings = new ArrayList<>();
        int rockIndex = 0;
        for (PositionSpec spec : list(script.rocks())) {
            buildings.add(new Building(
                    "rock-" + (++rockIndex), Team.NEUTRAL_ID, BuildingType.ROCK,
                    position(spec.x(), spec.y(), size, occupied), rules.building(BuildingType.ROCK).hp()
            ));
        }
        if (bossIndex > 0 || rockIndex > 0) {
            teams.add(new Team(Team.NEUTRAL_ID, "Neutral", "#9ca3af", Team.NEUTRAL_ID));
        }

        List<ResourceNode> resources = new ArrayList<>();
        int resourceIndex = 0;
        for (ResourceSpec spec : list(script.resources())) {
            List<PositionSpec> specCells = list(spec.cells()).isEmpty()
                    ? List.of(new PositionSpec(value(spec.x()), value(spec.y())))
                    : spec.cells();
            ResourceType type;
            try {
                type = text(spec.type()).isBlank()
                        ? ResourceType.WOOD
                        : ResourceType.valueOf(text(spec.type()).toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                throw invalid("Unsupported resource type: " + spec.type());
            }
            int perCell = type == ResourceType.SULFUR ? SULFUR_CELL_AMOUNT : CELL_AMOUNT;
            int amount = spec.amount() == null ? perCell : spec.amount();
            if (amount < 1) {
                throw invalid("Resource amount must be positive");
            }
            for (PositionSpec cell : specCells) {
                resources.add(new ResourceNode(
                        "resource-" + (++resourceIndex), type, position(cell.x(), cell.y(), size, occupied), amount
                ));
            }
        }

        MatchSetup setup;
        try {
            setup = starterPack.applyTo(new MatchSetup(
                    "custom-" + matchCode, matchCode, size, size, rules,
                    teams, units, headquarters, resources, buildings, terrain
            ));
            MatchFactory.create(setup);
        } catch (IllegalArgumentException exception) {
            throw invalid(exception.getMessage());
        }
        return new ParsedMap(setup, accountsPerTeam);
    }

    private Position position(int x, int y, int size, Set<String> occupied) {
        if (x < 0 || y < 0 || x >= size || y >= size) {
            throw invalid("All positions must be inside the map");
        }
        if (!occupied.add(x + ":" + y)) {
            throw invalid("Two initial objects cannot share position (" + x + ", " + y + ")");
        }
        return new Position(x, y);
    }

    private void validateTeam(int team, int teamCount) {
        if (team < 1 || team > teamCount) {
            throw invalid("Team numbers must be between 1 and " + teamCount);
        }
    }

    private String teamId(int number) {
        return "TEAM_" + number;
    }

    private String teamNumber(String teamId) {
        return teamId.substring("TEAM_".length());
    }

    private int value(Integer number) {
        return number == null ? 0 : number;
    }

    private String text(String value) {
        return value == null ? "" : value.trim();
    }

    private <T> List<T> list(List<T> value) {
        return value == null ? List.of() : value;
    }

    private ApiException invalid(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_MAP_SCRIPT", message);
    }

    public record ParsedMap(MatchSetup setup, int accountsPerTeam) {
    }

    public record MapScript(
            String map,
            Integer teams,
            Integer accountsPerTeam,
            List<String> factions,
            List<ResourceSpec> resources,
            List<HeadquartersSpec> headquarters,
            List<UnitSpec> units,
            List<String> terrain,
            List<PositionSpec> bosses,
            List<PositionSpec> rocks,
            Boolean shuffleHeadquarters
    ) {
    }

    /**
     * Deals the headquarters spots out again while allies keep the spots the script grouped for them: the spots of
     * one faction go as a block to a faction of the same size, and its teams are shuffled inside the block.
     * With one team per faction this is a plain shuffle.
     */
    static List<Integer> shuffleByFaction(List<Integer> owners, List<Team> teams, java.util.Random random) {
        java.util.function.IntFunction<String> factionOf = team -> teams.get(team - 1).factionId();
        java.util.Map<String, List<Integer>> spots = new java.util.LinkedHashMap<>();
        java.util.Map<String, List<Integer>> members = new java.util.LinkedHashMap<>();
        for (int spot = 0; spot < owners.size(); spot++) {
            String faction = factionOf.apply(owners.get(spot));
            spots.computeIfAbsent(faction, key -> new ArrayList<>()).add(spot);
            members.computeIfAbsent(faction, key -> new ArrayList<>()).add(owners.get(spot));
        }
        java.util.Map<Integer, List<String>> bySize = new java.util.TreeMap<>();
        spots.forEach((faction, cells) -> bySize.computeIfAbsent(cells.size(), key -> new ArrayList<>()).add(faction));
        Integer[] dealt = new Integer[owners.size()];
        for (List<String> factions : bySize.values()) {
            List<String> receivers = new ArrayList<>(factions);
            java.util.Collections.shuffle(receivers, random);
            for (int index = 0; index < factions.size(); index++) {
                List<Integer> block = spots.get(factions.get(index));
                List<Integer> team = new ArrayList<>(members.get(receivers.get(index)));
                java.util.Collections.shuffle(team, random);
                for (int slot = 0; slot < block.size(); slot++) {
                    dealt[block.get(slot)] = team.get(slot);
                }
            }
        }
        return List.of(dealt);
    }

    /** Top-left cell of a 2x2 boss, or the cell of a rock. */
    public record PositionSpec(int x, int y) {
    }

    /** A mine of one cell at (x, y), or one on each of cells; amount is what each of them holds. */
    public record ResourceSpec(Integer x, Integer y, Integer amount, String type, List<PositionSpec> cells) {
    }

    public record HeadquartersSpec(int team, int x, int y) {
    }

    public record UnitSpec(int team, int x, int y, String type) {
    }
}
