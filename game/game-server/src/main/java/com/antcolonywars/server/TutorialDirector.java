package com.antcolonywars.server;

import com.antcolonywars.core.ActionCommand;
import com.antcolonywars.core.CommandRejection;
import com.antcolonywars.core.MatchState;
import com.antcolonywars.core.MatchStatus;
import com.antcolonywars.core.Position;
import com.antcolonywars.core.QueueTickResult;
import com.antcolonywars.core.Team;
import com.antcolonywars.core.Terrain;
import com.antcolonywars.core.Unit;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Runs one tutorial match: pauses at every step, lets the match run once the player acts, moves on when the
 * step's condition holds and stops with a hint when everything is idle short of it.
 * Cells outside the open part of the map are rock in the match state, so nothing walks or shoots past it.
 */
final class TutorialDirector {
    /** Ticks with nothing going on before the match stops and shows the step's hint. */
    private static final int IDLE_TICKS = 2;
    private static final String DEFAULT_HINT = "Chưa đạt mục tiêu của bước này. Đọc lại hướng dẫn, sửa Main.java rồi bấm Chạy.";
    private static final String LOST_HINT = "Nhà chính đã vỡ. Bấm Thử lại bước này để quay về đầu bước.";
    private static final Map<String, String> ENTITY_NAMES = Map.ofEntries(
            Map.entry("WORKER", "Thợ"), Map.entry("MELEE", "Kiếm sĩ"), Map.entry("RANGED", "Cung thủ"),
            Map.entry("SIEGE", "Xe nỏ"), Map.entry("BOSS", "Trùm hang"), Map.entry("HQ", "Nhà chính"),
            Map.entry("BARRACKS", "Trại lính"), Map.entry("TOWER", "Tháp canh"), Map.entry("WALL", "Tường"),
            Map.entry("BRIDGE", "Cầu"), Map.entry("MINE", "Địa lôi"), Map.entry("ROCK", "Đá"),
            Map.entry("TORCH", "Đuốc"));

    private final TutorialScenario scenario;
    private final MatchCoordinator coordinator;
    private final String token;
    private final GameProfileProperties.Vision vision;
    private int stepIndex;
    private boolean running;
    private boolean finished;
    private String hint;
    /** Where the arrow points while the hint names targets still to destroy; null keeps the step's own arrow. */
    private TutorialScenario.Cell hintArrow;
    private int idleTicks;
    private long nextCommand;
    private final Set<String> rejections = new HashSet<>();
    /** Player units seen alive during this step, so the ones that died can be counted. */
    private Set<String> seenUnitIds = new HashSet<>();
    private long entryMines;
    private Set<String> activeGroups = new LinkedHashSet<>();
    /** Player units each enemy group has killed, for its kill limit. */
    private Map<String, Integer> groupKills = new HashMap<>();
    /** Player units alive after the last tick, to see which ones died during the next. */
    private Set<String> alivePlayerUnits = Set.of();
    private MatchCoordinator.Checkpoint checkpoint;
    private Set<String> checkpointGroups = Set.of();
    private Map<String, Integer> checkpointKills = Map.of();
    /** Closed cells beside the open area that are not real rock; the page draws them plain, without a wall. */
    private List<TutorialScenario.Cell> hiddenCells = List.of();

    TutorialDirector(TutorialScenario scenario, MatchCoordinator coordinator, String token) {
        this(scenario, coordinator, token, null);
    }

    /** vision is the torchlight the player sees by; null means the player sees the whole open area. */
    TutorialDirector(
            TutorialScenario scenario, MatchCoordinator coordinator, String token, GameProfileProperties.Vision vision
    ) {
        this.scenario = scenario;
        this.coordinator = coordinator;
        this.token = token;
        this.vision = vision;
        scenario.groups().forEach((name, group) -> {
            if (group.active()) {
                activeGroups.add(name);
            }
        });
        enter(0);
    }

    String token() {
        return token;
    }

    String matchId() {
        return coordinator.state().matchId();
    }

    synchronized View view() {
        TutorialScenario.Step step = scenario.steps().get(stepIndex);
        return new View(
                stepIndex + 1, scenario.steps().size(), step.id(), step.title(), step.message(), step.example(),
                hint, step.mode(), !running, finished, step.view(), hintArrow != null ? hintArrow : step.arrow(),
                step.highlight(), step.guide(),
                step.checks(), step.ui(), hiddenCells
        );
    }

    /** Units, buildings, headquarters and resources outside the open area, which the player must not see yet. */
    synchronized Set<String> closedIds(MatchState state) {
        TutorialScenario.Area view = current().view();
        Set<String> closed = new HashSet<>();
        if (view == null) {
            return closed;
        }
        state.units().stream().filter(unit -> !view.contains(unit.position().x(), unit.position().y()))
                .forEach(unit -> closed.add(unit.id()));
        state.buildings().stream().filter(building -> !view.contains(building.position().x(), building.position().y()))
                .forEach(building -> closed.add(building.id()));
        state.headquarters().stream().filter(hq -> !view.contains(hq.position().x(), hq.position().y()))
                .forEach(hq -> closed.add(hq.id()));
        state.resourceNodes().stream().filter(node -> !view.contains(node.position().x(), node.position().y()))
                .forEach(node -> closed.add(node.id()));
        return closed;
    }

    /** The player queued commands: a step that waits for code starts running. */
    synchronized boolean onBatch() {
        if (running || finished || !current().waitsForCode()) {
            return false;
        }
        resume();
        return true;
    }

    synchronized boolean onContinue() {
        if (running || finished || current().waitsForCode()) {
            return false;
        }
        if (current().done() == null) {
            complete();
        } else {
            resume();
        }
        return true;
    }

    /** Goes back to the state at the start of the current step. */
    synchronized boolean onRetry() {
        if (finished) {
            return false;
        }
        coordinator.restore(checkpoint);
        activeGroups = new LinkedHashSet<>(checkpointGroups);
        groupKills = new HashMap<>(checkpointKills);
        startFacts();
        pause(null);
        return true;
    }

    /** Called after every tick of this match; true when viewers need the new tutorial state. */
    synchronized boolean afterTick(QueueTickResult result) {
        if (!running) {
            return false;
        }
        for (CommandRejection rejection : result.rejections()) {
            if (rejection.teamId().equals(TutorialScenario.PLAYER_TEAM)) {
                rejections.add(TutorialCondition.Facts.rejection(rejection.action(), rejection.error().name()));
            }
        }
        MatchState state = coordinator.state();
        TutorialScenario.Step step = current();
        if (step.done() != null && step.done().holds(facts(state))) {
            complete();
            return true;
        }
        if (state.status() == MatchStatus.FINISHED) {
            pause(LOST_HINT);
            return true;
        }
        countKills(state);
        boolean enemyActing = driveEnemy(state);
        if (playerIdle(state) && state.projectiles().isEmpty() && !enemyActing && !bossAway(state)) {
            idleTicks++;
            if (idleTicks >= IDLE_TICKS) {
                pauseShort(step, state);
                return true;
            }
        } else {
            idleTicks = 0;
        }
        return false;
    }

    private TutorialScenario.Step current() {
        return scenario.steps().get(stepIndex);
    }

    private void complete() {
        if (stepIndex + 1 >= scenario.steps().size()) {
            finished = true;
            running = false;
            hint = null;
            hintArrow = null;
            coordinator.setPaused(true);
            return;
        }
        enter(stepIndex + 1);
    }

    /** Opens the step's part of the map, gives its resources, wakes its enemy groups and saves a checkpoint. */
    private void enter(int index) {
        stepIndex = index;
        TutorialScenario.Step step = current();
        activeGroups.addAll(step.activate());
        hiddenCells = hiddenCells(step.view());
        coordinator.updateState(state -> {
            List<Team> teams = state.teams();
            if (step.grant() != null) {
                teams = teams.stream().map(team -> team.id().equals(TutorialScenario.PLAYER_TEAM)
                        ? team.withStock(team.wood() + step.grant().wood(), team.meat() + step.grant().meat(),
                        team.sulfur() + step.grant().sulfur())
                        : team).toList();
            }
            return new MatchState(
                    state.matchId(), state.setupId(), state.rulesVersion(), state.status(), state.winnerTeamId(),
                    state.revision() + 1, state.eventSequence(), state.simulationTick(), state.mapWidth(),
                    state.mapHeight(), teams, state.units(), state.retiredUnitIds(), state.headquarters(),
                    state.resourceNodes(), state.buildings(), state.projectiles(), state.processedCommandIds(),
                    openTerrain(step.view())
            );
        });
        startFacts();
        pause(null);
        checkpoint = coordinator.checkpoint();
        checkpointGroups = Set.copyOf(activeGroups);
        checkpointKills = Map.copyOf(groupKills);
        if (step.done() != null && step.done().holds(facts(coordinator.state()))) {
            complete();
        }
    }

    private void resume() {
        running = true;
        hint = null;
        hintArrow = null;
        idleTicks = 0;
        coordinator.setPaused(false);
    }

    private void pause(String message) {
        running = false;
        hint = message;
        hintArrow = null;
        idleTicks = 0;
        coordinator.setPaused(true);
    }

    /**
     * Stops short of the step's goal with its hint. Targets still to destroy may stand in the dark, so the hint
     * names them with their cells and the arrow points at the first one.
     */
    private void pauseShort(TutorialScenario.Step step, MatchState state) {
        String base = step.hint() == null || step.hint().isBlank() ? DEFAULT_HINT : step.hint();
        List<String> left = step.done() == null || step.done().destroyed() == null ? List.of()
                : step.done().destroyed().stream().filter(id -> TutorialCondition.standing(state, id)).toList();
        if (step.hiddenNext() && !left.isEmpty() && vision != null
                && VisionFilter.apply(state, TutorialScenario.PLAYER_TEAM, vision).hiddenIds().containsAll(left)) {
            complete();
            return;
        }
        List<String> names = new ArrayList<>();
        Position first = null;
        for (String id : left) {
            Placed placed = placed(state, id);
            if (placed == null) {
                continue;
            }
            names.add(ENTITY_NAMES.getOrDefault(placed.type(), placed.type()) + " (" + id + ") ở ô ("
                    + placed.position().x() + ", " + placed.position().y() + ")");
            first = first == null ? placed.position() : first;
        }
        pause(names.isEmpty() ? base : base + " Còn lại: " + String.join(", ", names) + "; mũi tên chỉ chỗ đầu tiên.");
        hintArrow = first == null ? null : new TutorialScenario.Cell(first.x(), first.y());
    }

    private record Placed(String type, Position position) {
    }

    private static Placed placed(MatchState state, String id) {
        return state.units().stream().filter(unit -> unit.id().equals(id))
                .map(unit -> new Placed(unit.type(), unit.position())).findFirst()
                .or(() -> state.buildings().stream().filter(building -> building.id().equals(id))
                        .map(building -> new Placed(building.type().name(), building.position())).findFirst())
                .or(() -> state.headquarters().stream().filter(hq -> hq.id().equals(id))
                        .map(hq -> new Placed("HQ", hq.position())).findFirst())
                .orElse(null);
    }

    private void startFacts() {
        MatchState state = coordinator.state();
        alivePlayerUnits = aliveIds(state);
        rejections.clear();
        seenUnitIds = new HashSet<>(TutorialCondition.playerUnits(state, TutorialScenario.PLAYER_TEAM, null)
                .stream().map(Unit::id).toList());
        entryMines = TutorialCondition.enemyMines(state, TutorialScenario.PLAYER_TEAM);
    }

    /**
     * Player units that died this tick count against every active group with a kill limit; a group that reaches its
     * limit stops: it leaves the active groups and its queued commands are dropped, so its units stand still.
     */
    private void countKills(MatchState state) {
        Set<String> alive = aliveIds(state);
        long died = alivePlayerUnits.stream().filter(id -> !alive.contains(id)).count();
        alivePlayerUnits = alive;
        if (died == 0) {
            return;
        }
        for (String name : List.copyOf(activeGroups)) {
            TutorialScenario.Group group = scenario.groups().get(name);
            if (group == null || group.maxKills() <= 0) {
                continue;
            }
            int kills = groupKills.merge(name, (int) died, Integer::sum);
            if (kills >= group.maxKills()) {
                activeGroups.remove(name);
                scenario.enemy().units().stream()
                        .filter(piece -> name.equals(piece.group()))
                        .forEach(piece -> coordinator.clearQueue(TutorialScenario.ENEMY_TEAM, piece.id()));
            }
        }
    }

    private static Set<String> aliveIds(MatchState state) {
        return new HashSet<>(TutorialCondition.playerUnits(state, TutorialScenario.PLAYER_TEAM, null)
                .stream().map(Unit::id).toList());
    }

    private TutorialCondition.Facts facts(MatchState state) {
        Set<String> alive = new HashSet<>(TutorialCondition.playerUnits(state, TutorialScenario.PLAYER_TEAM, null)
                .stream().map(Unit::id).toList());
        seenUnitIds.addAll(alive);
        int lost = (int) seenUnitIds.stream().filter(id -> !alive.contains(id)).count();
        long mines = TutorialCondition.enemyMines(state, TutorialScenario.PLAYER_TEAM);
        return new TutorialCondition.Facts(
                state, TutorialScenario.PLAYER_TEAM, Set.copyOf(rejections), lost, (int) Math.max(0, entryMines - mines)
        );
    }

    /** The real terrain inside the open area, rock everywhere else. */
    private List<String> openTerrain(TutorialScenario.Area view) {
        List<String> rows = new ArrayList<>();
        for (int y = 0; y < scenario.size(); y++) {
            StringBuilder row = new StringBuilder(scenario.terrain().get(y));
            for (int x = 0; x < scenario.size(); x++) {
                if (view != null && !view.contains(x, y)) {
                    row.setCharAt(x, Terrain.BLOCKED);
                }
            }
            rows.add(row.toString());
        }
        return rows;
    }

    /**
     * Cells outside the open area that touch it on a side and are not rock on the real map. They are rock in the
     * match state only because the area is closed, so the page must not draw a wall along them.
     */
    private List<TutorialScenario.Cell> hiddenCells(TutorialScenario.Area view) {
        if (view == null) {
            return List.of();
        }
        List<TutorialScenario.Cell> cells = new ArrayList<>();
        for (int y = 0; y < scenario.size(); y++) {
            for (int x = 0; x < scenario.size(); x++) {
                if (view.contains(x, y) || scenario.terrain().get(y).charAt(x) == Terrain.BLOCKED) {
                    continue;
                }
                if (view.contains(x - 1, y) || view.contains(x + 1, y)
                        || view.contains(x, y - 1) || view.contains(x, y + 1)) {
                    cells.add(new TutorialScenario.Cell(x, y));
                }
            }
        }
        return List.copyOf(cells);
    }

    private boolean playerIdle(MatchState state) {
        List<String> subjects = new ArrayList<>();
        state.units().stream().filter(unit -> unit.teamId().equals(TutorialScenario.PLAYER_TEAM) && unit.hp() > 0)
                .forEach(unit -> subjects.add(unit.id()));
        state.headquarters().stream().filter(hq -> hq.teamId().equals(TutorialScenario.PLAYER_TEAM))
                .forEach(hq -> subjects.add(hq.id()));
        state.buildings().stream().filter(building -> building.teamId().equals(TutorialScenario.PLAYER_TEAM))
                .forEach(building -> subjects.add(building.id()));
        boolean constructing = state.buildings().stream()
                .anyMatch(building -> building.teamId().equals(TutorialScenario.PLAYER_TEAM) && building.constructing());
        return !constructing && coordinator.idle(TutorialScenario.PLAYER_TEAM, subjects);
    }

    private boolean bossAway(MatchState state) {
        return state.units().stream().anyMatch(unit -> unit.hp() > 0 && unit.home() != null
                && !unit.home().equals(unit.position()));
    }

    /**
     * Gives every idle unit of an active enemy group its next command: attack when a target is in range,
     * otherwise an assault unit steps toward the nearest target. True while the enemy is still doing something.
     */
    private boolean driveEnemy(MatchState state) {
        List<Unit> active = state.units().stream()
                .filter(unit -> unit.hp() > 0 && unit.teamId().equals(TutorialScenario.ENEMY_TEAM))
                .filter(unit -> activeGroups.contains(groupOf(unit.id())))
                .toList();
        if (active.isEmpty()) {
            return false;
        }
        // Fighters first, so a wave meets the army instead of walking past it to a lone worker.
        Set<Position> targets = TutorialMoves.fighterCellsOf(state, TutorialScenario.PLAYER_TEAM);
        if (targets.isEmpty()) {
            targets = TutorialMoves.cellsOf(state, TutorialScenario.PLAYER_TEAM);
        }
        List<ActionCommand> commands = new ArrayList<>();
        boolean busy = false;
        for (Unit unit : active) {
            if (!coordinator.idle(TutorialScenario.ENEMY_TEAM, List.of(unit.id()))) {
                busy = true;
                continue;
            }
            TutorialScenario.Group group = scenario.groups().get(groupOf(unit.id()));
            ActionCommand command = TutorialMoves.next(
                    state, unit, TutorialScenario.ENEMY_TEAM, targets, coordinator.rules().unit(unit.type()).range(),
                    group != null && group.assault(), false, "tutorial-enemy-" + (++nextCommand)
            );
            if (command != null) {
                commands.add(command);
            }
        }
        if (!commands.isEmpty()) {
            coordinator.enqueue(TutorialScenario.ENEMY_TEAM, "tutorial-enemy-batch-" + (++nextCommand), commands);
        }
        return busy || !commands.isEmpty();
    }

    private String groupOf(String unitId) {
        return scenario.enemy().units().stream()
                .filter(piece -> piece.id().equals(unitId))
                .map(TutorialScenario.Piece::group)
                .findFirst()
                .orElse("");
    }

    /**
     * What the player's screen shows: step number out of the total, the step's text and example code,
     * the hint when the match stopped short of the goal, whether the match waits for the player,
     * where the open map, the arrow and the highlighted targets are, the guide entries to point at,
     * what the page checks before Continue, which page controls blink, and the closed cells beside the open area
     * that are not real rock.
     */
    public record View(
            int step,
            int stepCount,
            String id,
            String title,
            String message,
            String example,
            String hint,
            String mode,
            boolean waiting,
            boolean finished,
            TutorialScenario.Area view,
            TutorialScenario.Cell arrow,
            List<String> highlight,
            List<String> guide,
            List<String> checks,
            List<String> ui,
            List<TutorialScenario.Cell> hiddenCells
    ) {
    }

}
