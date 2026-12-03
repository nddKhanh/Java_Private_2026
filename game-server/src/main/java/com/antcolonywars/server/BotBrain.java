package com.antcolonywars.server;

import com.antcolonywars.core.ActionCommand;
import com.antcolonywars.core.AttackCommand;
import com.antcolonywars.core.BuildCommand;
import com.antcolonywars.core.Building;
import com.antcolonywars.core.BuildingType;
import com.antcolonywars.core.Cost;
import com.antcolonywars.core.Direction;
import com.antcolonywars.core.HarvestCommand;
import com.antcolonywars.core.Headquarters;
import com.antcolonywars.core.MatchState;
import com.antcolonywars.core.MoveCommand;
import com.antcolonywars.core.Position;
import com.antcolonywars.core.Projectile;
import com.antcolonywars.core.ResourceNode;
import com.antcolonywars.core.ResourceType;
import com.antcolonywars.core.RuleSet;
import com.antcolonywars.core.SpawnCommand;
import com.antcolonywars.core.Team;
import com.antcolonywars.core.Terrain;
import com.antcolonywars.core.Unit;
import com.antcolonywars.core.UnitType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * A computer player. It sees only what its torchlight shows, remembers what it has seen, and sends the same commands
 * a player's code sends: workers harvest, scout, light the way and build; fighters clear bosses, defend and
 * send out groups that grow as the match goes on.
 */
final class BotBrain {
    /** Cells around the headquarters or a building in which a visible enemy calls the army home. */
    private static final int HOME_RADIUS = 11;
    /** Ticks a sighting of an enemy unit counts for. */
    private static final int SIGHTING_TICKS = 400;
    private static final int TASK_TICKS = 420;
    /** Ticks without new meat after which the bot throws in everything it has. */
    private static final int STARVING_TICKS = 500;
    private static final int THINK_TICKS = 2;
    private static final int MAX_WORKERS = 13;
    private static final int MAX_TOWERS = 8;
    /** One more tower is allowed every this many ticks. */
    private static final int TOWER_TICKS = 250;
    private static final int MAX_WALLS = 36;
    private static final int MAX_MINES = 24;
    /** Walking distance from home at which the ways in are walled off. */
    private static final int RING = 10;
    /** Cells of a way in left open between its walls. */
    private static final int GATE = 4;
    /** More siege engines than this only block each other at home. */
    private static final int MAX_SIEGE = 6;
    private static final int MAX_TORCHES = 20;
    private static final int MAX_BARRACKS = 6;
    /** One more barracks is allowed every this many ticks. */
    private static final int BARRACKS_TICKS = 500;
    private static final int FIRST_GROUP = 3;
    /** Groups grow by one fighter every this many ticks. */
    private static final int GROUP_GROWTH_TICKS = 100;
    private static final int MAX_GROUP = 40;
    /** Fewest fighters sent against a boss. */
    private static final int BOSS_GROUP = 6;
    /** Order of a fighter sent against the enemy; any other order is the id of a boss. */
    private static final String ENEMY = "";
    /** Order of a fighter that has gathered in front of the enemy and storms in with the others gathered there. */
    private static final String ASSAULT = "!";
    /** Walking distance short of the enemy headquarters where a group gathers, beyond its towers and walls. */
    private static final int STAGING = 22;
    /** Ticks the first fighter gathered waits for the others before the assault goes anyway. */
    private static final int GATHER_TICKS = 200;
    /** Fighters beyond this only crowd the bot's own tunnels. */
    private static final int MAX_FIGHTERS = 90;

    private record Task(BuildingType type, Position cell, long since) {
    }

    private record Sighting(String type, Position position, long tick) {
    }

    private record Foe(String id, String type, List<Position> cells, int hp, boolean unit) {
    }

    private final MatchCoordinator coordinator;
    private final String teamId;
    private final GameProfileProperties.Vision vision;
    private final RuleSet rules;
    private final Random random;

    private long ticks;
    private long nextId;
    private int groups;
    /** What each fighter sent out is after. */
    private final Map<String, String> orders = new HashMap<>();
    /** Enemies are near home now. */
    private boolean raided;
    /** When the fighters now gathered in front of the enemy began to gather; -1 when none are there. */
    private long gatherSince = -1;

    private long[] lastLit;
    private final Set<Position> rocks = new HashSet<>();
    private final Map<String, Building> enemyBuildings = new HashMap<>();
    private final Map<String, Unit> bosses = new HashMap<>();
    private final Map<String, Sighting> sightings = new HashMap<>();
    private final Map<String, Integer> amounts = new HashMap<>();
    private final Map<String, Position> harvestCells = new HashMap<>();
    private final Map<String, Task> tasks = new HashMap<>();
    private final List<Task> openTasks = new ArrayList<>();
    private final Set<String> scouts = new HashSet<>();
    private final Map<String, Integer> stuck = new HashMap<>();
    /** Every way into the home ring, as the cells across it; worked out once. */
    private List<List<Position>> gates;
    /** Own team and its allies. */
    private Set<String> friends = Set.of();
    /** The headquarters still stands; without it the bot fights on from what is left. */
    private boolean homeStands;
    private final Map<String, Headquarters> enemyHqs = new HashMap<>();
    /** Where the bot looks for an enemy it has not found yet. */
    private Position guess;
    /** Times a build was sent for a cell; one that keeps failing hides something the bot cannot see. */
    private final Map<Position, Integer> buildTries = new HashMap<>();
    /** Meat at the last look, and when it last grew. */
    private int lastMeat;
    private long lastGain;

    // What one round of thinking works on.
    private MatchState state;
    private boolean[][] lit;
    private BotGrid grid;
    private Team team;
    private Headquarters hq;
    private Set<String> idle;
    private List<Unit> own;
    private List<Foe> foes;
    private List<Position> foeUnitCells;
    private int wood;
    private int meat;
    private int sulfur;
    private int[] homeField;

    BotBrain(
            MatchCoordinator coordinator, String teamId, GameProfileProperties.Vision vision, long seed
    ) {
        this.coordinator = coordinator;
        this.teamId = teamId;
        this.vision = vision;
        this.rules = coordinator.rules();
        this.random = new Random(seed);
    }

    /** Called after every tick of the match; decides every few ticks. */
    void afterTick() {
        ticks++;
        if (ticks % THINK_TICKS != 0) {
            return;
        }
        think();
    }

    private void think() {
        MatchState full = coordinator.state();
        hq = full.headquarters().stream().filter(item -> item.teamId().equals(teamId) && item.hp() > 0)
                .findFirst().orElse(null);
        homeStands = hq != null;
        if (!homeStands) {
            hq = makeshiftHome(full);
        }
        if (hq == null || full.winnerTeamId() != null) {
            return;
        }
        friends = VisionFilter.factionTeams(full, teamId);
        look(full);
        team = state.teams().stream().filter(item -> item.id().equals(teamId)).findFirst().orElseThrow();
        wood = team.wood();
        meat = team.meat();
        if (meat > lastMeat) {
            lastGain = ticks;
        }
        lastMeat = meat;
        sulfur = team.sulfur();
        own = state.units().stream().filter(unit -> unit.teamId().equals(teamId) && unit.hp() > 0).toList();
        List<String> subjects = new ArrayList<>(own.stream().map(Unit::id).toList());
        subjects.add(hq.id());
        ownBuildings(BuildingType.BARRACKS).forEach(building -> subjects.add(building.id()));
        idle = coordinator.idleSubjects(teamId, subjects);
        buildGrid();
        homeField = grid.field(List.of(hq.position()), 1, true);

        planBuildings();
        commandWorkers();
        commandArmy();
        train();
    }

    /** Where a team without a headquarters gathers: a barracks, any building or any unit; null when nothing is left. */
    private Headquarters makeshiftHome(MatchState full) {
        return full.buildings().stream()
                .filter(building -> building.teamId().equals(teamId) && building.hp() > 0)
                .min(Comparator.comparingInt(building -> building.type() == BuildingType.BARRACKS ? 0 : 1))
                .map(Building::position)
                .or(() -> full.units().stream().filter(unit -> unit.teamId().equals(teamId) && unit.hp() > 0)
                        .map(Unit::position).findFirst())
                .map(position -> new Headquarters("", teamId, position, 1))
                .orElse(null);
    }

    // ---- Seeing and remembering ------------------------------------------------------------------------------

    private void look(MatchState full) {
        VisionFilter.View view = VisionFilter.apply(full, teamId, vision, coordinator.allLit());
        state = view.state();
        lit = view.lit();
        if (lastLit == null) {
            lastLit = new long[state.mapWidth() * state.mapHeight()];
        }
        for (int y = 0; y < state.mapHeight(); y++) {
            for (int x = 0; x < state.mapWidth(); x++) {
                if (lit[y][x]) {
                    lastLit[y * state.mapWidth() + x] = ticks;
                }
            }
        }
        rocks.removeIf(this::isLit);
        enemyBuildings.values().removeIf(building -> isLit(building.position()));
        for (Building building : state.buildings()) {
            if (building.type() == BuildingType.ROCK) {
                rocks.add(building.position());
            } else if (!friends.contains(building.teamId()) && building.type() != BuildingType.MINE) {
                enemyBuildings.put(building.id(), building);
            }
        }
        enemyHqs.values().removeIf(item -> isLit(item.position()));
        for (Headquarters item : state.headquarters()) {
            if (!friends.contains(item.teamId()) && item.hp() > 0) {
                enemyHqs.put(item.id(), item);
            }
        }
        List<ResourceNode> known = new ArrayList<>();
        for (ResourceNode node : state.resourceNodes()) {
            // Only mines that have been lit once are known.
            if (lastLit[node.position().y() * state.mapWidth() + node.position().x()] > 0) {
                known.add(node);
            }
            if (!view.dimResourceIds().contains(node.id())) {
                amounts.put(node.id(), node.amount());
            }
        }
        state = new MatchState(
                state.matchId(), state.setupId(), state.rulesVersion(), state.status(), state.winnerTeamId(),
                state.revision(), state.eventSequence(), state.simulationTick(), state.mapWidth(), state.mapHeight(),
                state.teams(), state.units(), state.retiredUnitIds(), state.headquarters(), known, state.buildings(),
                state.projectiles(), state.processedCommandIds(), state.terrain()
        );
        bosses.values().removeIf(boss -> isLit(boss.home() == null ? boss.position() : boss.home()));
        foes = new ArrayList<>();
        foeUnitCells = new ArrayList<>();
        for (Unit unit : state.units()) {
            if (friends.contains(unit.teamId()) || unit.hp() <= 0) {
                continue;
            }
            List<Position> cells = TutorialMoves.cells(unit.position(), unit.width());
            foes.add(new Foe(unit.id(), unit.type(), cells, unit.hp(), true));
            if (isBoss(unit.type())) {
                bosses.put(unit.id(), unit);
            } else {
                foeUnitCells.addAll(cells);
                sightings.put(unit.id(), new Sighting(unit.type(), unit.position(), ticks));
            }
        }
        sightings.values().removeIf(sighting -> ticks - sighting.tick() > SIGHTING_TICKS);
        for (Building building : state.buildings()) {
            boolean target = !friends.contains(building.teamId()) && building.hp() > 0 && switch (building.type()) {
                case BARRACKS, TOWER, WALL -> true;
                default -> false;
            };
            if (target) {
                foes.add(new Foe(building.id(), building.type().name(), List.of(building.position()), building.hp(), false));
            }
        }
        enemyHqs.values().stream().filter(item -> isLit(item.position()))
                .forEach(item -> foes.add(new Foe(item.id(), "HQ", List.of(item.position()), item.hp(), false)));
    }

    private boolean isLit(Position cell) {
        return cell.y() >= 0 && cell.y() < lit.length && cell.x() >= 0 && cell.x() < lit[0].length && lit[cell.y()][cell.x()];
    }

    private void buildGrid() {
        grid = new BotGrid(state.mapWidth(), state.mapHeight());
        for (int y = 0; y < grid.height; y++) {
            for (int x = 0; x < grid.width; x++) {
                char cell = Terrain.at(state.terrain(), new Position(x, y));
                grid.solid[grid.index(x, y)] = cell == Terrain.BLOCKED;
                grid.river[grid.index(x, y)] = cell == Terrain.RIVER;
            }
        }
        rocks.forEach(cell -> grid.rock[grid.index(cell)] = true);
        for (Building building : state.buildings()) {
            int at = grid.index(building.position());
            boolean mine = friends.contains(building.teamId());
            switch (building.type()) {
                // A bridge still being built is neither crossed nor built again.
                case BRIDGE -> {
                    grid.river[at] = false;
                    grid.solid[at] |= building.constructing();
                }
                case TORCH -> grid.taken[at] = true;
                case MINE, BARRACKS, TOWER, WALL -> {
                    if (mine) {
                        grid.solid[at] = true;
                    }
                }
                default -> {
                }
            }
        }
        enemyBuildings.values().forEach(building -> {
            switch (building.type()) {
                case BARRACKS, TOWER, WALL -> grid.enemyBuilding[grid.index(building.position())] = true;
                case BRIDGE -> grid.river[grid.index(building.position())] = false;
                default -> {
                }
            }
        });
        state.headquarters().stream().filter(item -> item.hp() > 0 && friends.contains(item.teamId()))
                .forEach(item -> grid.solid[grid.index(item.position())] = true);
        enemyHqs.values().forEach(item -> grid.enemyBuilding[grid.index(item.position())] = true);
        for (ResourceNode node : state.resourceNodes()) {
            if (left(node) > 0) {
                grid.ore[grid.index(node.position())] = true;
            }
        }
        for (Unit unit : state.units()) {
            if (unit.hp() > 0) {
                TutorialMoves.cells(unit.position(), unit.width()).forEach(cell -> grid.unit[grid.index(cell)] = true);
            }
        }
        bosses.values().forEach(boss -> addDanger(boss.position(), rules.boss().aggroRange() + 2, 45));
        enemyBuildings.values().stream().filter(building -> building.type() == BuildingType.TOWER)
                .forEach(tower -> addDanger(tower.position(), rules.tower().range() + 1, 45));
        sightings.values().stream()
                .filter(sighting -> ticks - sighting.tick() < 60 && !sighting.type().equals("WORKER"))
                .forEach(sighting -> addDanger(sighting.position(), 5, 15));
    }

    private void addDanger(Position center, int radius, int cost) {
        for (int y = center.y() - radius; y <= center.y() + radius; y++) {
            for (int x = center.x() - radius; x <= center.x() + radius; x++) {
                if (grid.inside(x, y)) {
                    grid.danger[grid.index(x, y)] += cost;
                }
            }
        }
    }

    /** What a mine is known to hold; one never seen counts as full. */
    private int left(ResourceNode node) {
        return amounts.getOrDefault(node.id(), 1);
    }

    // ---- Buildings -------------------------------------------------------------------------------------------

    private List<Building> ownBuildings(BuildingType type) {
        return state.buildings().stream()
                .filter(building -> building.teamId().equals(teamId) && building.hp() > 0 && building.type() == type)
                .toList();
    }

    private long planned(BuildingType type) {
        return openTasks.stream().filter(task -> task.type() == type).count()
                + tasks.values().stream().filter(task -> task.type() == type).count();
    }

    private long total(BuildingType type) {
        return ownBuildings(type).size() + planned(type);
    }

    private void planBuildings() {
        Set<String> alive = new HashSet<>(own.stream().map(Unit::id).toList());
        // Work of a dead or late worker goes back on the list; stale work is dropped.
        tasks.entrySet().removeIf(entry -> {
            if (ticks - entry.getValue().since() > TASK_TICKS) {
                return true;
            }
            if (!alive.contains(entry.getKey())) {
                openTasks.add(entry.getValue());
                return true;
            }
            return false;
        });
        openTasks.removeIf(task -> ticks - task.since() > TASK_TICKS);
        openTasks.removeIf(task -> task.type() != BuildingType.BRIDGE
                && !grid.free(task.cell().x(), task.cell().y()));
        long workers = own.stream().filter(this::isWorker).count();
        long fighters = own.size() - workers;
        boolean seenEnemy = !sightings.isEmpty() || !enemyBuildings.isEmpty();

        if (total(BuildingType.BARRACKS) == 0) {
            if (workers >= 2 || !homeStands) {
                plan(BuildingType.BARRACKS, barracksSite());
            }
            return;
        }
        if (planned(BuildingType.BARRACKS) + planned(BuildingType.TOWER) == 0) {
            long allowed = Math.min(MAX_BARRACKS, 1 + ticks / BARRACKS_TICKS);
            if (total(BuildingType.BARRACKS) < allowed && wood >= cost(BuildingType.BARRACKS).wood() + 30 && meat >= 100) {
                plan(BuildingType.BARRACKS, barracksSite());
            } else if (total(BuildingType.TOWER) < Math.min(MAX_TOWERS, 1 + ticks / TOWER_TICKS) && fighters >= 3
                    && (seenEnemy || ticks > 300) && wood >= cost(BuildingType.TOWER).wood() + 20) {
                plan(BuildingType.TOWER, towerSite());
            }
        }
        if (planned(BuildingType.MINE) < (workers >= 9 ? 2 : 1) && total(BuildingType.MINE) < MAX_MINES && workers >= 5
                && sulfur >= cost(BuildingType.MINE).sulfur() && wood >= 20) {
            plan(BuildingType.MINE, mineSite());
        }
        if (planned(BuildingType.WALL) < 1 && workers >= 5 && total(BuildingType.WALL) < MAX_WALLS
                && total(BuildingType.TOWER) > 0 && wood >= 50 && ticks % 10 == 0) {
            plan(BuildingType.WALL, wallSite());
        }
        if (planned(BuildingType.BRIDGE) == 0 && wood >= 120 && fighters >= 4 && ticks % (THINK_TICKS * 20L) == 0) {
            plan(BuildingType.BRIDGE, bridgeSite());
        }
    }

    private void plan(BuildingType type, Position cell) {
        if (cell != null) {
            openTasks.add(new Task(type, cell, ticks));
        }
    }

    private Cost cost(BuildingType type) {
        return rules.buildingCost(type);
    }

    /** The nearest enemy headquarters the bot knows, or where it looks for one. */
    private Position enemyHome() {
        return enemyHqs.values().stream().map(Headquarters::position)
                .min(Comparator.comparingInt(hq.position()::manhattanDistance)).orElseGet(this::guessedHome);
    }

    /** The far end of the map at first; once that is seen, the farthest floor never lit. */
    private Position guessedHome() {
        if (guess == null) {
            guess = new Position(grid.width - 1 - hq.position().x(), grid.height - 1 - hq.position().y());
        }
        int at = grid.index(guess);
        if (lastLit[at] > 0 || grid.solid[at] || homeField[at] >= BotGrid.FAR) {
            guess = darkCells().stream().max(Comparator.comparingInt(hq.position()::manhattanDistance)).orElse(guess);
        }
        return guess;
    }

    /** The walk of a siege engine from the headquarters to the enemy, nearest cells first. */
    private List<Position> road() {
        int[] field = grid.field(List.of(enemyHome()), 2, false);
        Position at = null;
        for (int y = hq.position().y() - 4; y <= hq.position().y() + 4; y++) {
            for (int x = hq.position().x() - 4; x <= hq.position().x() + 4; x++) {
                if (grid.inside(x, y) && field[grid.index(x, y)] < BotGrid.FAR
                        && (at == null || field[grid.index(x, y)] < field[grid.index(at)])) {
                    at = new Position(x, y);
                }
            }
        }
        List<Position> road = new ArrayList<>();
        while (at != null && road.size() < 400) {
            road.add(at);
            Position next = null;
            for (Direction direction : Direction.values()) {
                Position cell = at.move(direction);
                if (grid.inside(cell.x(), cell.y()) && field[grid.index(cell)] < field[grid.index(next == null ? at : next)]) {
                    next = cell;
                }
            }
            at = next;
        }
        return road;
    }

    private Position barracksSite() {
        Position best = null;
        int bestScore = Integer.MAX_VALUE;
        for (int y = hq.position().y() - 8; y <= hq.position().y() + 8; y++) {
            for (int x = hq.position().x() - 8; x <= hq.position().x() + 8; x++) {
                int apart = Math.max(Math.abs(x - hq.position().x()), Math.abs(y - hq.position().y()));
                if (apart < 3 || !grid.free(x, y) || homeField[grid.index(x, y)] >= BotGrid.FAR) {
                    continue;
                }
                int open = 0;
                for (int dy = -2; dy <= 2; dy++) {
                    for (int dx = -2; dx <= 2; dx++) {
                        open += grid.free(x + dx, y + dy) ? 1 : 0;
                    }
                }
                int score = homeField[grid.index(x, y)] * 2 - open * 2;
                if (open >= 20 && score < bestScore && keepsRoad(new Position(x, y))) {
                    bestScore = score;
                    best = new Position(x, y);
                }
            }
        }
        return best;
    }

    /** The ways into home: the floor exactly RING steps away, split into stretches that touch, the enemy's side first. */
    private List<List<Position>> gates() {
        if (gates != null) {
            return gates;
        }
        BotGrid bare = new BotGrid(grid.width, grid.height);
        for (int y = 0; y < grid.height; y++) {
            for (int x = 0; x < grid.width; x++) {
                bare.solid[bare.index(x, y)] = Terrain.at(state.terrain(), new Position(x, y)) != Terrain.GROUND;
            }
        }
        int[] steps = bare.field(List.of(hq.position()), 1, false);
        Set<Position> ring = new java.util.LinkedHashSet<>();
        for (int at = 0; at < steps.length; at++) {
            if (steps[at] == RING) {
                ring.add(bare.cell(at));
            }
        }
        int[] enemy = bare.field(List.of(enemyHome()), 1, false);
        gates = new ArrayList<>();
        while (!ring.isEmpty()) {
            List<Position> gate = new ArrayList<>();
            java.util.ArrayDeque<Position> open = new java.util.ArrayDeque<>(List.of(ring.iterator().next()));
            ring.remove(open.peek());
            while (!open.isEmpty()) {
                Position cell = open.poll();
                gate.add(cell);
                for (Position other : List.copyOf(ring)) {
                    if (apart(cell, other) <= 1) {
                        ring.remove(other);
                        open.add(other);
                    }
                }
            }
            // Ordered along the gate, so its middle is the middle of the way in.
            gate.sort(Comparator.comparingInt((Position cell) -> cell.x() - cell.y()).thenComparingInt(Position::x));
            if (gate.getFirst().x() - gate.getFirst().y() == gate.getLast().x() - gate.getLast().y()) {
                gate.sort(Comparator.comparingInt(Position::x));
            }
            gates.add(gate);
        }
        gates.sort(Comparator.comparingInt(gate -> gate.stream().mapToInt(cell -> enemy[bare.index(cell)]).min().orElse(BotGrid.FAR)));
        return gates;
    }

    /** The cells of a way in that stay open, in its middle. */
    private static List<Position> opening(List<Position> gate) {
        int from = Math.max(0, (gate.size() - GATE) / 2);
        return gate.subList(from, Math.min(gate.size(), from + GATE));
    }

    /** The next wall: gates on the enemy's side first, filled from their sides toward the opening. */
    private Position wallSite() {
        int tries = 0;
        for (List<Position> gate : gates()) {
            List<Position> open = opening(gate);
            for (int i = 0; i < gate.size(); i++) {
                Position cell = gate.get(i % 2 == 0 ? i / 2 : gate.size() - 1 - i / 2);
                if (open.contains(cell) || !buildable(cell)) {
                    continue;
                }
                if (keepsRoad(cell)) {
                    return cell;
                }
                buildTries.merge(cell, 2, Integer::sum);
                if (++tries >= 4) {
                    return null;
                }
            }
        }
        return null;
    }

    /** A tower just inside the gate that has the fewest, within reach of its opening. */
    private Position towerSite() {
        List<Building> towers = ownBuildings(BuildingType.TOWER);
        return gates().stream()
                .min(Comparator.comparingLong(gate -> towers.stream()
                        .filter(tower -> gate.stream().anyMatch(cell -> apart(cell, tower.position()) <= 4)).count()))
                .map(gate -> {
                    Position middle = gate.get(gate.size() / 2);
                    List<Position> spots = new ArrayList<>();
                    for (int dy = -4; dy <= 4; dy++) {
                        for (int dx = -4; dx <= 4; dx++) {
                            Position cell = new Position(middle.x() + dx, middle.y() + dy);
                            if (grid.inside(cell.x(), cell.y()) && buildable(cell) && !opening(gate).contains(cell)
                                    && homeField[grid.index(cell)] < RING && grid.leavesWayAround(cell.x(), cell.y())) {
                                spots.add(cell);
                            }
                        }
                    }
                    spots.sort(Comparator.comparingInt(middle::manhattanDistance));
                    return spots.stream().limit(6).filter(this::keepsRoad).findFirst().orElse(null);
                }).orElse(null);
    }

    private boolean buildable(Position cell) {
        return grid.free(cell.x(), cell.y()) && buildTries.getOrDefault(cell, 0) < 2
                && homeField[grid.index(cell)] < BotGrid.FAR;
    }

    /** A mine on the enemy's way: in front of home, halfway, or at the door of an enemy headquarters already found. */
    private Position mineSite() {
        List<Position> road = road();
        if (road.size() < 16) {
            return null;
        }
        // The far sites cost workers, so a small workforce mines its own side only.
        long workers = own.stream().filter(this::isWorker).count();
        int step = switch (workers >= 8 ? random.nextInt(3) : 0) {
            case 0 -> 12 + random.nextInt(5);
            case 1 -> road.size() / 2 + random.nextInt(Math.max(1, road.size() / 5));
            default -> enemyHqs.isEmpty() ? road.size() * 2 / 3 : road.size() - 4 - random.nextInt(5);
        };
        Position near = road.get(Math.clamp(step, 0, road.size() - 1));
        List<Position> spots = new ArrayList<>();
        for (int dy = -3; dy <= 3; dy++) {
            for (int dx = -3; dx <= 3; dx++) {
                Position cell = new Position(near.x() + dx, near.y() + dy);
                if (grid.inside(cell.x(), cell.y()) && buildable(cell) && apart(cell, hq.position()) > 5) {
                    spots.add(cell);
                }
            }
        }
        java.util.Collections.shuffle(spots, random);
        spots.sort(Comparator.comparingInt(near::manhattanDistance));
        return spots.stream().limit(5).filter(this::keepsRoad).findFirst().orElse(null);
    }

    /** True when a building there neither closes nor narrows the way to the enemy: wide squads keep their road too. */
    private boolean keepsRoad(Position cell) {
        int at = grid.index(cell);
        for (int body = 3; body >= 2; body--) {
            int before = walkFromHome(body);
            grid.solid[at] = true;
            int after = walkFromHome(body);
            grid.solid[at] = false;
            if (before < BotGrid.FAR && after > before + 2) {
                return false;
            }
        }
        return true;
    }

    /** Shortest walk of a body of that side from around the headquarters to the enemy. */
    private int walkFromHome(int body) {
        int[] field = grid.field(List.of(enemyHome()), body, false);
        int best = BotGrid.FAR;
        for (int y = hq.position().y() - 4; y <= hq.position().y() + 4; y++) {
            for (int x = hq.position().x() - 4; x <= hq.position().x() + 4; x++) {
                if (grid.inside(x, y)) {
                    best = Math.min(best, field[grid.index(x, y)]);
                }
            }
        }
        return best;
    }

    /** A river cell whose bridge shortens the walk from home to the enemy by a good stretch. */
    private Position bridgeSite() {
        int[] there = grid.field(List.of(enemyHome()), 1, false);
        int[] back = grid.field(List.of(hq.position()), 1, false);
        int walk = BotGrid.FAR;
        for (Direction direction : Direction.values()) {
            Position door = hq.position().move(direction);
            if (grid.inside(door.x(), door.y())) {
                walk = Math.min(walk, there[grid.index(door)]);
            }
        }
        Position best = null;
        int saved = 5;
        for (int at = 0; at < grid.river.length; at++) {
            if (!grid.river[at]) {
                continue;
            }
            Position cell = grid.cell(at);
            int out = BotGrid.FAR;
            int in = BotGrid.FAR;
            for (Direction direction : Direction.values()) {
                Position bank = cell.move(direction);
                if (grid.free(bank.x(), bank.y())) {
                    out = Math.min(out, there[grid.index(bank)]);
                    in = Math.min(in, back[grid.index(bank)]);
                }
            }
            if (out < BotGrid.FAR && in < BotGrid.FAR && walk - (out + in + 2) > saved) {
                saved = walk - (out + in + 2);
                best = cell;
            }
        }
        return best;
    }

    // ---- Workers ---------------------------------------------------------------------------------------------

    private boolean isWorker(Unit unit) {
        return UnitType.WORKER.name().equals(unit.type());
    }

    private static boolean isBoss(String type) {
        return UnitType.BOSS.name().equals(type);
    }

    private void commandWorkers() {
        List<Unit> workers = own.stream().filter(this::isWorker).toList();
        if (coordinator.allLit() && !armyReachesEnemy()) {
            lastStand(workers);
            return;
        }
        Set<String> ids = new HashSet<>(workers.stream().map(Unit::id).toList());
        harvestCells.keySet().retainAll(ids);
        scouts.retainAll(ids);
        int wanted = workers.size() >= 8 ? 2 : workers.size() >= 3 ? 1 : 0;
        for (Unit worker : workers) {
            if (scouts.size() < wanted && !tasks.containsKey(worker.id()) && unexplored()) {
                scouts.add(worker.id());
            }
        }
        for (Task task : List.copyOf(openTasks)) {
            if (!canPay(task.type())) {
                continue;
            }
            workers.stream()
                    .filter(worker -> !tasks.containsKey(worker.id()) && !scouts.contains(worker.id()))
                    .min(Comparator.comparingInt(worker -> worker.position().manhattanDistance(task.cell())))
                    .ifPresent(worker -> {
                        tasks.put(worker.id(), task);
                        harvestCells.remove(worker.id());
                        openTasks.remove(task);
                    });
        }
        // Wood promised to buildings is not spent on anything else this round.
        for (Task task : tasks.values()) {
            wood -= cost(task.type()).wood();
            sulfur -= cost(task.type()).sulfur();
        }
        for (Unit worker : workers) {
            if (!idle.contains(worker.id())) {
                continue;
            }
            if (flee(worker)) {
                continue;
            }
            Task task = tasks.get(worker.id());
            if (task != null) {
                build(worker, task);
            } else if (!plantTorch(worker) && !(scouts.contains(worker.id()) && scout(worker))) {
                harvest(worker);
            }
        }
    }

    private boolean armyReachesEnemy() {
        int[][] toEnemy = fields(attackGoal());
        return fighters().stream().anyMatch(unit -> toEnemy[unit.width() - 1][grid.index(unit.position())] < BotGrid.FAR);
    }

    /** Once the match collapses and no fighter can reach the enemy, the workers march on its headquarters themselves. */
    private void lastStand(List<Unit> workers) {
        int[] field = grid.field(List.of(enemyHome()), 1, true);
        for (Unit worker : workers) {
            if (idle.contains(worker.id()) && !shoot(worker, null)) {
                walk(worker, field, 2);
            }
        }
    }

    private boolean canPay(BuildingType type) {
        Cost cost = cost(type);
        return team.wood() >= cost.wood() && team.sulfur() >= cost.sulfur();
    }

    private boolean flee(Unit worker) {
        boolean threatened = foes.stream().anyMatch(foe -> foe.unit() && !foe.type().equals("WORKER")
                && foe.cells().stream().anyMatch(cell -> apart(cell, worker.position()) <= (isBoss(foe.type())
                ? rules.boss().aggroRange() : 4)));
        if (!threatened) {
            return false;
        }
        long friends = own.stream().filter(unit -> !isWorker(unit) && apart(unit.position(), worker.position()) <= 4).count();
        if (friends >= 3) {
            return false;
        }
        if (homeField[grid.index(worker.position())] <= 2) {
            send(AttackCommand.nearest(id(), teamId, worker.id()));
            return true;
        }
        harvestCells.remove(worker.id());
        return walk(worker, homeField, 2);
    }

    private void build(Unit worker, Task task) {
        Position cell = task.cell();
        boolean taken = task.type() == BuildingType.BRIDGE ? !grid.river[grid.index(cell)] : !grid.free(cell.x(), cell.y());
        if (taken) {
            tasks.remove(worker.id());
            return;
        }
        for (Direction direction : Direction.values()) {
            if (worker.position().move(direction).equals(cell)) {
                if (grid.unit[grid.index(cell)]) {
                    return;
                }
                if (buildTries.merge(cell, 1, Integer::sum) > 2) {
                    tasks.remove(worker.id());
                } else if (canPay(task.type())) {
                    send(new BuildCommand(id(), teamId, worker.id(), name(task.type().name()), task.type(), direction));
                    tasks.remove(worker.id());
                }
                return;
            }
        }
        if (worker.position().equals(cell)) {
            stepAside(worker);
            return;
        }
        int[] field = grid.field(List.of(cell), 1, true);
        if (!walk(worker, field, 3)) {
            giveUp(worker, () -> tasks.remove(worker.id()));
        }
    }

    /** A torch where a worker stands far from any other light of its own. */
    private boolean plantTorch(Unit worker) {
        if (ownBuildings(BuildingType.TORCH).size() >= MAX_TORCHES || !canPay(BuildingType.TORCH)
                || wood < cost(BuildingType.TORCH).wood() + 20 || sulfur < cost(BuildingType.TORCH).sulfur()) {
            return false;
        }
        if (apart(worker.position(), hq.position()) < 11 || state.buildings().stream()
                .anyMatch(building -> building.teamId().equals(teamId) && apart(building.position(), worker.position()) < 10)) {
            return false;
        }
        for (Direction direction : Direction.values()) {
            Position cell = worker.position().move(direction);
            if (grid.free(cell.x(), cell.y()) && !grid.unit[grid.index(cell)]
                    && buildTries.merge(cell, 1, Integer::sum) <= 2) {
                send(new BuildCommand(id(), teamId, worker.id(), name("TORCH"), BuildingType.TORCH, direction));
                wood -= cost(BuildingType.TORCH).wood();
                sulfur -= cost(BuildingType.TORCH).sulfur();
                return true;
            }
        }
        return false;
    }

    /** Some floor within reach has never been seen, so mines may still turn up. */
    private boolean neverLit() {
        for (int at = 0; at < lastLit.length; at++) {
            if (lastLit[at] == 0 && !grid.solid[at] && !grid.river[at] && homeField[at] < BotGrid.FAR) {
                return true;
            }
        }
        return false;
    }

    private boolean unexplored() {
        return !darkCells().isEmpty();
    }

    /** Floor never seen, or not seen for long once everything has been seen. */
    private List<Position> darkCells() {
        List<Position> never = new ArrayList<>();
        List<Position> stale = new ArrayList<>();
        for (int at = 0; at < lastLit.length; at++) {
            if (!grid.solid[at] && !grid.river[at] && homeField[at] < BotGrid.FAR) {
                if (lastLit[at] == 0) {
                    never.add(grid.cell(at));
                } else if (ticks - lastLit[at] > 1200) {
                    stale.add(grid.cell(at));
                }
            }
        }
        return never.isEmpty() ? stale : never;
    }

    private boolean scout(Unit worker) {
        List<Position> dark = darkCells();
        if (dark.isEmpty()) {
            scouts.remove(worker.id());
            return false;
        }
        if (walk(worker, grid.field(dark, 1, true), 4)) {
            return true;
        }
        giveUp(worker, () -> scouts.remove(worker.id()));
        return false;
    }

    private void harvest(Unit worker) {
        Position cell = harvestCells.get(worker.id());
        ResourceNode node = cell == null ? null : mineAt(cell);
        if (node == null || left(node) <= 0 || grid.danger[grid.index(cell)] >= 40) {
            harvestCells.remove(worker.id());
            cell = chooseMine(worker);
            if (cell == null) {
                if (!scout(worker) && homeField[grid.index(worker.position())] < 3) {
                    stepAside(worker);
                }
                return;
            }
            harvestCells.put(worker.id(), cell);
        }
        if (worker.position().equals(cell)) {
            for (int i = 0; i < 2; i++) {
                send(new HarvestCommand(id(), teamId, worker.id()));
            }
            stuck.remove(worker.id());
            return;
        }
        if (!walk(worker, grid.field(List.of(cell), 1, true), 4)) {
            giveUp(worker, () -> harvestCells.remove(worker.id()));
        }
    }

    private ResourceNode mineAt(Position cell) {
        return state.resourceNodes().stream().filter(node -> node.position().equals(cell)).findFirst().orElse(null);
    }

    private Position chooseMine(Unit worker) {
        int[] field = grid.field(List.of(worker.position()), 1, true);
        Map<ResourceType, Integer> busy = new HashMap<>();
        harvestCells.values().forEach(cell -> {
            ResourceNode node = mineAt(cell);
            if (node != null) {
                busy.merge(node.type(), 1, Integer::sum);
            }
        });
        Set<Position> taken = new HashSet<>(harvestCells.values());
        Position best = null;
        int bestScore = Integer.MAX_VALUE;
        for (ResourceNode node : state.resourceNodes()) {
            if (left(node) <= 0) {
                continue;
            }
            for (Position cell : List.of(node.position())) {
                int at = grid.index(cell);
                if (taken.contains(cell) || field[at] >= BotGrid.FAR || grid.danger[at] >= 40) {
                    continue;
                }
                int score = field[at] + wanted(node.type()) + 5 * busy.getOrDefault(node.type(), 0)
                        + (grid.unit[at] && !cell.equals(worker.position()) ? 12 : 0)
                        // Mines close to the enemy are left for when the near ones run out.
                        + Math.max(0, 14 - cell.manhattanDistance(enemyHome())) * 3 + random.nextInt(3);
                if (score < bestScore) {
                    bestScore = score;
                    best = cell;
                }
            }
        }
        return best;
    }

    /** Lower is more wanted: a resource the team is short of. */
    private int wanted(ResourceType type) {
        return switch (type) {
            case MEAT -> Math.clamp(team.meat() / 8, 0, 45);
            case WOOD -> Math.clamp(team.wood() / 8, 0, 45) + 2;
            case SULFUR -> team.sulfur() < 25 ? 12 : team.sulfur() < 60 ? 30 : 60;
        };
    }

    /** After a few failed tries a unit drops what it was doing and steps aside. */
    private void giveUp(Unit unit, Runnable drop) {
        if (stuck.merge(unit.id(), 1, Integer::sum) >= 4) {
            stuck.remove(unit.id());
            drop.run();
            stepAside(unit);
        }
    }

    // ---- Army ------------------------------------------------------------------------------------------------

    private List<Unit> fighters() {
        return own.stream().filter(unit -> !isWorker(unit)).toList();
    }

    private void commandArmy() {
        List<Unit> fighters = fighters();
        orders.keySet().retainAll(fighters.stream().map(Unit::id).toList());
        // A group whose boss has fallen goes on to the enemy.
        orders.replaceAll((unit, order) -> order.equals(ENEMY) || order.equals(ASSAULT) || bosses.containsKey(order) ? order : ENEMY);
        List<Foe> raiders = foes.stream().filter(foe -> foe.unit() && !isBoss(foe.type()) && nearHome(foe)).toList();
        raided = !raiders.isEmpty();
        sendGroup(fighters);

        List<Position> rally = List.of(rally());
        int[][] toRally = fields(rally);
        int[][] toEnemy = fields(attackGoal());
        int[][] toStaging = fields(List.of(staging()));
        assault(fighters, toStaging);
        Map<String, int[][]> toBoss = new HashMap<>();
        new HashSet<>(orders.values()).stream().filter(order -> !order.equals(ENEMY) && !order.equals(ASSAULT))
                .forEach(id -> toBoss.put(id, fields(TutorialMoves.cells(bosses.get(id).position(), 2))));
        int[][] toRaiders = fields(raiders.stream().flatMap(foe -> foe.cells().stream()).toList());
        List<Position> hostile = new ArrayList<>(foeUnitCells);
        foes.stream().filter(foe -> !foe.unit()).forEach(foe -> hostile.addAll(foe.cells()));
        int[][] toFoes = fields(hostile);

        for (Unit unit : fighters) {
            String order = orders.get(unit.id());
            if (!idle.contains(unit.id()) || shoot(unit, order)) {
                continue;
            }
            int body = unit.width() - 1;
            int at = grid.index(unit.position());
            boolean moved = false;
            if (order == null && raided && toRaiders[body][at] < BotGrid.FAR) {
                moved = march(unit, toRaiders[body], 1);
            } else if (toFoes[body][at] <= (order == null ? 5 : 10)) {
                moved = march(unit, toFoes[body], 1);
            } else if (order != null) {
                int[][] goal = switch (order) {
                    case ENEMY -> toStaging;
                    case ASSAULT -> toEnemy;
                    default -> toBoss.get(order);
                };
                // A group walks the road of its siege engines wherever that road reaches, so nobody walks against it.
                int[] field = goal[1][at] < BotGrid.FAR ? goal[1] : goal[body];
                if (!order.equals(ENEMY) || field[at] > gatherRadius()) {
                    moved = march(unit, field, 2);
                }
            } else if (toRally[body][at] > 2 + Math.sqrt(fighters.size())) {
                moved = march(unit, toRally[body], 2);
            }
            // Whoever stands still near an enemy keeps attacking on its own.
            if (!moved && foes.stream().anyMatch(foe -> foe.cells().stream().anyMatch(cell -> apart(cell, unit.position()) <= 10))) {
                send(AttackCommand.nearest(id(), teamId, unit.id()));
            }
        }
    }

    /** Where groups sent against the enemy gather: on the road, STAGING steps short of the enemy headquarters. */
    private Position staging() {
        List<Position> road = road();
        return road.isEmpty() ? enemyHome() : road.get(Math.max(0, road.size() - 1 - STAGING));
    }

    private double gatherRadius() {
        return 2 + Math.sqrt(groupSize());
    }

    /** Fighters gathered in front of the enemy storm in together once most of those sent are there, or after a wait. */
    private void assault(List<Unit> fighters, int[][] toStaging) {
        List<Unit> sent = fighters.stream().filter(unit -> ENEMY.equals(orders.get(unit.id()))).toList();
        List<Unit> gathered = sent.stream()
                .filter(unit -> toStaging[unit.width() - 1][grid.index(unit.position())] <= gatherRadius())
                .toList();
        if (gathered.isEmpty()) {
            gatherSince = -1;
            return;
        }
        if (gatherSince < 0) {
            gatherSince = ticks;
        }
        if (gathered.size() * 10 >= sent.size() * 7 || ticks - gatherSince >= GATHER_TICKS) {
            gathered.forEach(unit -> orders.put(unit.id(), ASSAULT));
            gatherSince = -1;
        }
    }

    private int[][] fields(List<Position> goals) {
        return new int[][]{grid.field(goals, 1, false), grid.field(goals, 2, false)};
    }

    /** Fighters that make a group: a few at first, more the longer the match lasts. */
    private int groupSize() {
        return (int) Math.min(MAX_GROUP, FIRST_GROUP + ticks / GROUP_GROWTH_TICKS);
    }

    /** As soon as the fighters waiting at home make a group they leave; groups on their way are not waited for. */
    private void sendGroup(List<Unit> fighters) {
        List<Unit> waiting = fighters.stream().filter(unit -> !orders.containsKey(unit.id())).toList();
        boolean noMines = state.resourceNodes().stream().noneMatch(node -> left(node) > 0) && !neverLit();
        boolean starving = meat < 45 && (noMines || own.stream().noneMatch(this::isWorker)
                || ticks - lastGain > STARVING_TICKS);
        // Once the match collapses no barracks is left to make up a group, so everyone goes.
        if (waiting.isEmpty() || waiting.size() < groupSize() && !starving && !coordinator.allLit()) {
            return;
        }
        String order = ENEMY;
        if (waiting.size() >= BOSS_GROUP) {
            int[] field = grid.field(List.of(rally()), 1, false);
            order = bosses.values().stream()
                    .filter(boss -> !orders.containsValue(boss.id()) && field[grid.index(boss.position())] < 60)
                    .min(Comparator.comparingInt(boss -> field[grid.index(boss.position())]))
                    .map(Unit::id).orElse(ENEMY);
        }
        for (Unit unit : waiting) {
            orders.put(unit.id(), order);
        }
        groups++;
    }

    private boolean nearHome(Foe foe) {
        return foe.cells().stream().anyMatch(cell -> apart(cell, hq.position()) <= HOME_RADIUS
                || state.buildings().stream().anyMatch(building -> building.teamId().equals(teamId)
                && (building.type() == BuildingType.BARRACKS || building.type() == BuildingType.TOWER)
                && apart(cell, building.position()) <= 6));
    }

    /** Where the army waits: on the road a little out of home, clear of the doors of the barracks. */
    private Position rally() {
        List<Position> road = road();
        return road.isEmpty() ? hq.position() : road.get(Math.min(road.size() - 1, 10));
    }

    private List<Position> attackGoal() {
        return List.of(enemyHome());
    }

    /** Attacks on its own, which picks the nearest target, or the fullest block for a siege engine; false without one. */
    private boolean shoot(Unit unit, String order) {
        RuleSet.UnitStats stats = rules.unit(unit.type());
        List<Position> from = TutorialMoves.cells(unit.position(), unit.width());
        boolean target = foes.stream()
                .filter(foe -> !isBoss(foe.type()) || foe.id().equals(order) || foe.cells().stream().anyMatch(cell ->
                        from.stream().anyMatch(mine -> apart(mine, cell) <= rules.boss().aggroRange())))
                .anyMatch(foe -> aimAt(from, foe.cells(), stats.range()) != null);
        if (target) {
            send(AttackCommand.nearest(id(), teamId, unit.id()));
        }
        return target;
    }

    /** The cell of a target a shot reaches past walls and rocks, or null. */
    private Position aimAt(List<Position> from, List<Position> target, int range) {
        for (Position cell : target) {
            int away = from.stream().mapToInt(mine -> range <= 1 ? apart(mine, cell) : mine.manhattanDistance(cell))
                    .min().orElse(Integer.MAX_VALUE);
            if (away < 1 || away > range) {
                continue;
            }
            Position muzzle = from.stream().min(Comparator.comparingInt((Position mine) -> mine.manhattanDistance(cell))
                    .thenComparingInt(Position::y).thenComparingInt(Position::x)).orElseThrow();
            if (clearShot(muzzle, cell, target)) {
                return cell;
            }
        }
        return null;
    }

    private boolean clearShot(Position from, Position to, List<Position> target) {
        if (from.equals(to)) {
            return false;
        }
        Projectile shot = new Projectile("aim", teamId, "aim", "aim", from, to, 1);
        while (true) {
            Position next = shot.nextPosition();
            if (target.contains(next)) {
                return true;
            }
            int at = grid.index(next);
            if (Terrain.at(state.terrain(), next) == Terrain.BLOCKED || grid.rock[at]) {
                return false;
            }
            if (shot.reachesDestinationNext()) {
                return false;
            }
            shot = shot.moveNext();
        }
    }

    // ---- Training --------------------------------------------------------------------------------------------

    private void train() {
        long workers = own.stream().filter(this::isWorker).count();
        boolean mines = state.resourceNodes().stream().anyMatch(node -> left(node) > 0) || neverLit();
        long target = !mines ? 2 : Math.min(MAX_WORKERS, 4 + ticks / 150);
        Cost workerCost = rules.unitCost(UnitType.WORKER);
        boolean barracks = !ownBuildings(BuildingType.BARRACKS).isEmpty();
        if (homeStands && workers < target && idle.contains(hq.id()) && pays(workerCost) && (barracks || workers < 5)) {
            Direction door = door(hq.position(), 1, true);
            if (door != null) {
                send(spawn(hq.id(), UnitType.WORKER, door));
                pay(workerCost);
            }
        }
        for (Building source : ownBuildings(BuildingType.BARRACKS)) {
            if (source.constructing() || !idle.contains(source.id()) || fighters().size() >= MAX_FIGHTERS) {
                continue;
            }
            for (UnitType type : wishes()) {
                Cost cost = rules.unitCost(type);
                boolean keepWorkers = workers < Math.min(target, 4) && meat < cost.meat() + workerCost.meat();
                Direction door = door(source.position(), rules.unit(type).size(), false);
                if (pays(cost) && !keepWorkers && door != null) {
                    send(spawn(source.id(), type, door));
                    pay(cost);
                    break;
                }
            }
        }
    }

    /** Unit types in the order the army lacks them, weighed against what the enemy has shown. */
    private List<UnitType> wishes() {
        double melee = 4;
        double ranged = 4;
        double siege = 1.6;
        for (Sighting sighting : sightings.values()) {
            switch (sighting.type()) {
                case "MELEE" -> ranged += 0.35;
                case "RANGED" -> melee += 0.35;
                case "SIEGE" -> melee += 0.5;
                default -> {
                }
            }
        }
        for (Building building : enemyBuildings.values()) {
            siege += building.type() == BuildingType.TOWER ? 0.8 : building.type() == BuildingType.WALL ? 0.2 : 0;
        }
        Map<UnitType, Double> share = new HashMap<>();
        share.put(UnitType.MELEE, melee);
        share.put(UnitType.RANGED, ranged);
        share.put(UnitType.SIEGE, siege);
        List<Unit> fighters = fighters();
        Map<UnitType, Double> lack = new HashMap<>();
        share.forEach((type, weight) -> lack.put(type, (1 + fighters.stream()
                .filter(unit -> unit.type().equals(type.name())).count()) / weight));
        if (fighters.stream().filter(unit -> unit.type().equals(UnitType.SIEGE.name())).count() >= MAX_SIEGE) {
            share.remove(UnitType.SIEGE);
        }
        List<UnitType> order = new ArrayList<>(share.keySet());
        order.sort(Comparator.comparingDouble(lack::get));
        // Saving up for a siege engine is worth it only while nobody attacks and the army is not tiny.
        if (order.getFirst() == UnitType.SIEGE && !raided && fighters.size() >= 5
                && meat >= 60 && wood >= 60 && !pays(rules.unitCost(UnitType.SIEGE)) && meat < 260) {
            return List.of(UnitType.SIEGE);
        }
        return order;
    }

    private boolean pays(Cost cost) {
        return wood >= cost.wood() && meat >= cost.meat() && sulfur >= cost.sulfur();
    }

    private void pay(Cost cost) {
        wood -= cost.wood();
        meat -= cost.meat();
        sulfur -= cost.sulfur();
    }

    private SpawnCommand spawn(String sourceId, UnitType type, Direction door) {
        String unitId = name(type.name());
        return new SpawnCommand(id(), teamId, sourceId, unitId, unitId, type.name(), door);
    }

    /** A side of a building with room for a new unit. */
    private Direction door(Position from, int body, boolean worker) {
        for (Direction direction : Direction.values()) {
            Position at = switch (direction) {
                case RIGHT -> new Position(from.x() + 1, from.y());
                case LEFT -> new Position(from.x() - body, from.y());
                case DOWN -> new Position(from.x(), from.y() + 1);
                case UP -> new Position(from.x(), from.y() - body);
            };
            if (grid.standable(at.x(), at.y(), body, worker) && vacant(at, body, null)) {
                TutorialMoves.cells(at, body).forEach(cell -> grid.unit[grid.index(cell)] = true);
                return direction;
            }
        }
        return null;
    }

    // ---- Moving ----------------------------------------------------------------------------------------------

    private boolean vacant(Position at, int body, Unit self) {
        List<Position> mine = self == null ? List.of() : TutorialMoves.cells(self.position(), self.width());
        return TutorialMoves.cells(at, body).stream()
                .allMatch(cell -> grid.inside(cell.x(), cell.y()) && (!grid.unit[grid.index(cell)] || mine.contains(cell)));
    }

    /** Walks a worker down a field, breaking rocks and bridging rivers on the way. */
    private boolean walk(Unit worker, int[] field, int steps) {
        Position at = worker.position();
        for (int step = 0; step < steps; step++) {
            Direction best = null;
            int bestValue = field[grid.index(at)];
            for (Direction direction : shuffled()) {
                Position next = at.move(direction);
                if (grid.inside(next.x(), next.y()) && field[grid.index(next)] < bestValue
                        && !grid.solid[grid.index(next)] && vacant(next, 1, worker)) {
                    best = direction;
                    bestValue = field[grid.index(next)];
                }
            }
            if (best == null) {
                return step > 0 || sidestep(worker, field);
            }
            Position next = at.move(best);
            int cell = grid.index(next);
            if (grid.rock[cell]) {
                if (step == 0) {
                    send(new AttackCommand(id(), teamId, worker.id(), next));
                    send(new AttackCommand(id(), teamId, worker.id(), next));
                }
                return true;
            }
            if (grid.river[cell]) {
                Cost cost = cost(BuildingType.BRIDGE);
                if (step == 0 && team.wood() >= cost.wood() && wood >= 0 && buildTries.merge(next, 1, Integer::sum) <= 3) {
                    send(new BuildCommand(id(), teamId, worker.id(), name("BRIDGE"), BuildingType.BRIDGE, best));
                    wood -= cost.wood();
                    return true;
                }
                return step > 0;
            }
            if (grid.enemyBuilding[cell]) {
                return step > 0;
            }
            send(new MoveCommand(id(), teamId, worker.id(), best));
            at = next;
        }
        grid.unit[grid.index(at)] = true;
        stuck.remove(worker.id());
        return true;
    }

    /** Walks a fighter down a field; a rock in the way of a siege engine or an enemy wall is shot. */
    private boolean march(Unit unit, int[] field, int steps) {
        Position at = unit.position();
        for (int step = 0; step < steps; step++) {
            Direction best = null;
            int bestValue = field[grid.index(at)];
            for (Direction direction : shuffled()) {
                Position next = at.move(direction);
                if (grid.inside(next.x(), next.y()) && field[grid.index(next)] < bestValue
                        && grid.standable(next.x(), next.y(), unit.width(), false) && vacant(next, unit.width(), unit)) {
                    best = direction;
                    bestValue = field[grid.index(next)];
                }
            }
            if (best == null) {
                return step > 0 || breakThrough(unit, field) || sidestep(unit, field);
            }
            send(new MoveCommand(id(), teamId, unit.id(), best));
            at = at.move(best);
            TutorialMoves.cells(at, unit.width()).forEach(cell -> grid.unit[grid.index(cell)] = true);
        }
        return true;
    }

    private boolean breakThrough(Unit unit, int[] field) {
        for (Direction direction : Direction.values()) {
            Position next = unit.position().move(direction);
            if (!grid.inside(next.x(), next.y()) || field[grid.index(next)] >= field[grid.index(unit.position())]) {
                continue;
            }
            for (Position cell : TutorialMoves.cells(next, unit.width())) {
                if (grid.inside(cell.x(), cell.y()) && grid.rock[grid.index(cell)]
                        && UnitType.SIEGE.name().equals(unit.type())) {
                    send(new AttackCommand(id(), teamId, unit.id(), cell));
                    return true;
                }
            }
        }
        return false;
    }

    /** Now and then a blocked unit moves to a neighbor that is no closer, so queues untangle. */
    private boolean sidestep(Unit unit, int[] field) {
        if (field[grid.index(unit.position())] >= BotGrid.FAR || random.nextInt(3) != 0) {
            return false;
        }
        return stepAside(unit);
    }

    private boolean stepAside(Unit unit) {
        for (Direction direction : shuffled()) {
            Position next = unit.position().move(direction);
            if (grid.standable(next.x(), next.y(), unit.width(), isWorker(unit)) && vacant(next, unit.width(), unit)) {
                send(new MoveCommand(id(), teamId, unit.id(), direction));
                TutorialMoves.cells(next, unit.width()).forEach(cell -> grid.unit[grid.index(cell)] = true);
                return true;
            }
        }
        return false;
    }

    private List<Direction> shuffled() {
        List<Direction> directions = new ArrayList<>(List.of(Direction.values()));
        java.util.Collections.shuffle(directions, random);
        return directions;
    }

    private static int apart(Position a, Position b) {
        return Math.max(Math.abs(a.x() - b.x()), Math.abs(a.y() - b.y()));
    }

    // ---- Sending ---------------------------------------------------------------------------------------------

    private void send(ActionCommand command) {
        coordinator.enqueue(teamId, "bot-batch-" + com.antcolonywars.core.CommandQueue.subjectOf(command) + "-" + ticks,
                List.of(command));
    }

    private String id() {
        return "bot-command-" + teamId + "-" + ++nextId;
    }

    private String name(String type) {
        return "b" + teamId.charAt(teamId.length() - 1) + "-" + type.toLowerCase(java.util.Locale.ROOT) + "-" + ++nextId;
    }

    /** What the bot is doing, for logs and tests. */
    String describe() {
        Collection<Unit> fighters = own == null ? List.of() : fighters();
        return "groups=" + groups + " out=" + orders.size() + " workers=" + (own == null ? 0 : own.size() - fighters.size())
                + " fighters=" + fighters.size();
    }
}
