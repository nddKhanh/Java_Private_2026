package com.antcolonywars.server;

import com.antcolonywars.core.ActionCommand;
import com.antcolonywars.core.AttackCommand;
import com.antcolonywars.core.BuildingType;
import com.antcolonywars.core.CommandRejection;
import com.antcolonywars.core.Direction;
import com.antcolonywars.core.MatchState;
import com.antcolonywars.core.MatchStatus;
import com.antcolonywars.core.MoveCommand;
import com.antcolonywars.core.Position;
import com.antcolonywars.core.QueueTickResult;
import com.antcolonywars.core.Team;
import com.antcolonywars.core.Terrain;
import com.antcolonywars.core.Unit;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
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

    private final TutorialScenario scenario;
    private final MatchCoordinator coordinator;
    private final String token;
    private int stepIndex;
    private boolean running;
    private boolean finished;
    private String hint;
    private int idleTicks;
    private long nextCommand;
    private final Set<String> rejections = new HashSet<>();
    /** Player units seen alive during this step, so the ones that died can be counted. */
    private Set<String> seenUnitIds = new HashSet<>();
    private long entryMines;
    private Set<String> activeGroups = new LinkedHashSet<>();
    private MatchCoordinator.Checkpoint checkpoint;
    private Set<String> checkpointGroups = Set.of();

    TutorialDirector(TutorialScenario scenario, MatchCoordinator coordinator, String token) {
        this.scenario = scenario;
        this.coordinator = coordinator;
        this.token = token;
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
                hint, step.mode(), !running, finished, step.view(), step.arrow(), step.highlight(), step.guide(),
                step.checks(), step.ui()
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
        boolean enemyActing = driveEnemy(state);
        if (playerIdle(state) && state.projectiles().isEmpty() && !enemyActing && !bossAway(state)) {
            idleTicks++;
            if (idleTicks >= IDLE_TICKS) {
                pause(step.hint() == null || step.hint().isBlank() ? DEFAULT_HINT : step.hint());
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
    }

    private void resume() {
        running = true;
        hint = null;
        idleTicks = 0;
        coordinator.setPaused(false);
    }

    private void pause(String message) {
        running = false;
        hint = message;
        idleTicks = 0;
        coordinator.setPaused(true);
    }

    private void startFacts() {
        MatchState state = coordinator.state();
        rejections.clear();
        seenUnitIds = new HashSet<>(TutorialCondition.playerUnits(state, TutorialScenario.PLAYER_TEAM, null)
                .stream().map(Unit::id).toList());
        entryMines = TutorialCondition.enemyMines(state, TutorialScenario.PLAYER_TEAM);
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
        Set<Position> targets = playerCells(state);
        List<ActionCommand> commands = new ArrayList<>();
        boolean busy = false;
        for (Unit unit : active) {
            if (!coordinator.idle(TutorialScenario.ENEMY_TEAM, List.of(unit.id()))) {
                busy = true;
                continue;
            }
            int range = coordinator.rules().unit(unit.type()).range();
            String id = "tutorial-enemy-" + (++nextCommand);
            if (distance(cells(unit.position(), unit.width()), targets) <= range) {
                commands.add(new AttackCommand(id, TutorialScenario.ENEMY_TEAM, unit.id(), null, null));
                continue;
            }
            TutorialScenario.Group group = scenario.groups().get(groupOf(unit.id()));
            if (group != null && group.assault()) {
                Direction step = stepToward(state, unit, targets, range);
                if (step != null) {
                    commands.add(new MoveCommand(id, TutorialScenario.ENEMY_TEAM, unit.id(), step));
                }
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

    private Set<Position> playerCells(MatchState state) {
        Set<Position> cells = new HashSet<>();
        state.units().stream().filter(unit -> unit.hp() > 0 && unit.teamId().equals(TutorialScenario.PLAYER_TEAM))
                .forEach(unit -> cells.addAll(cells(unit.position(), unit.width())));
        state.buildings().stream()
                .filter(building -> building.hp() > 0 && building.teamId().equals(TutorialScenario.PLAYER_TEAM)
                        && building.type() != BuildingType.MINE)
                .forEach(building -> cells.add(building.position()));
        state.headquarters().stream().filter(hq -> hq.hp() > 0 && hq.teamId().equals(TutorialScenario.PLAYER_TEAM))
                .forEach(hq -> cells.add(hq.position()));
        return cells;
    }

    /** First step of the shortest walk to a cell from which a target is in range; null when there is none. */
    private Direction stepToward(MatchState state, Unit unit, Set<Position> targets, int range) {
        if (targets.isEmpty()) {
            return null;
        }
        Direction step = search(state, unit, targets, range, true);
        return step != null ? step : search(state, unit, targets, range, false);
    }

    private Direction search(MatchState state, Unit unit, Set<Position> targets, int range, boolean avoidUnits) {
        Set<Position> blocked = blockedCells(state, unit, avoidUnits);
        Map<Position, Direction> firstStep = new HashMap<>();
        ArrayDeque<Position> frontier = new ArrayDeque<>();
        frontier.add(unit.position());
        firstStep.put(unit.position(), null);
        int limit = state.mapWidth() * state.mapHeight();
        while (!frontier.isEmpty() && firstStep.size() <= limit) {
            Position from = frontier.removeFirst();
            for (Direction direction : Direction.values()) {
                Position next = from.move(direction);
                if (firstStep.containsKey(next) || !fits(state, next, unit.width(), blocked)) {
                    continue;
                }
                Direction first = firstStep.get(from) == null ? direction : firstStep.get(from);
                firstStep.put(next, first);
                if (distance(cells(next, unit.width()), targets) <= range) {
                    return first;
                }
                frontier.addLast(next);
            }
        }
        return null;
    }

    private Set<Position> blockedCells(MatchState state, Unit mover, boolean avoidUnits) {
        Set<Position> blocked = new HashSet<>();
        state.resourceNodes().forEach(node -> blocked.add(node.position()));
        state.headquarters().stream().filter(hq -> hq.hp() > 0).forEach(hq -> blocked.add(hq.position()));
        state.buildings().stream()
                .filter(building -> building.hp() > 0 && building.type() != BuildingType.BRIDGE)
                .forEach(building -> blocked.add(building.position()));
        if (avoidUnits) {
            state.units().stream().filter(unit -> unit.hp() > 0 && !unit.id().equals(mover.id()))
                    .forEach(unit -> blocked.addAll(cells(unit.position(), unit.width())));
        }
        return blocked;
    }

    private boolean fits(MatchState state, Position topLeft, int size, Set<Position> blocked) {
        for (Position cell : cells(topLeft, size)) {
            if (cell.x() < 0 || cell.y() < 0 || cell.x() >= state.mapWidth() || cell.y() >= state.mapHeight()
                    || blocked.contains(cell)) {
                return false;
            }
            char terrain = Terrain.at(state.terrain(), cell);
            boolean bridge = state.buildings().stream().anyMatch(building -> building.hp() > 0
                    && building.type() == BuildingType.BRIDGE && building.position().equals(cell));
            if (terrain != Terrain.GROUND && !(terrain == Terrain.RIVER && bridge)) {
                return false;
            }
        }
        return true;
    }

    private static List<Position> cells(Position topLeft, int size) {
        List<Position> cells = new ArrayList<>();
        for (int dy = 0; dy < size; dy++) {
            for (int dx = 0; dx < size; dx++) {
                cells.add(new Position(topLeft.x() + dx, topLeft.y() + dy));
            }
        }
        return cells;
    }

    private static int distance(List<Position> from, Set<Position> to) {
        int best = Integer.MAX_VALUE;
        for (Position a : from) {
            for (Position b : to) {
                best = Math.min(best, Math.abs(a.x() - b.x()) + Math.abs(a.y() - b.y()));
            }
        }
        return best;
    }

    /**
     * What the player's screen shows: step number out of the total, the step's text and example code,
     * the hint when the match stopped short of the goal, whether the match waits for the player,
     * where the open map, the arrow and the highlighted targets are, the guide entries to point at,
     * what the page checks before Continue and which page controls blink.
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
            List<String> ui
    ) {
    }

}
