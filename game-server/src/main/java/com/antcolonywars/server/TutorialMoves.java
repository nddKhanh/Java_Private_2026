package com.antcolonywars.server;

import com.antcolonywars.core.ActionCommand;
import com.antcolonywars.core.AttackCommand;
import com.antcolonywars.core.BuildingType;
import com.antcolonywars.core.Direction;
import com.antcolonywars.core.MatchState;
import com.antcolonywars.core.MoveCommand;
import com.antcolonywars.core.Position;
import com.antcolonywars.core.Terrain;
import com.antcolonywars.core.Unit;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** How a computer-driven unit picks its next command: attack what is in range, or walk toward the nearest target. */
final class TutorialMoves {
    private TutorialMoves() {
    }

    /**
     * Attack when a target is in range; otherwise, when {@code advance} is set, a step toward the nearest target.
     * Null when the unit has nothing to do. Mines block the walk unless {@code overMines} is set.
     */
    static ActionCommand next(
            MatchState state, Unit unit, String teamId, Set<Position> targets, int range, boolean advance,
            boolean overMines, String commandId
    ) {
        if (targets.isEmpty()) {
            return null;
        }
        if (distance(cells(unit.position(), unit.width()), targets) <= range) {
            return new AttackCommand(commandId, teamId, unit.id(), null, null);
        }
        if (!advance) {
            return null;
        }
        Direction step = search(state, unit, targets, range, true, overMines);
        if (step == null) {
            step = search(state, unit, targets, range, false, overMines);
        }
        return step == null ? null : new MoveCommand(commandId, teamId, unit.id(), step);
    }

    /** Cells of the living units, buildings and headquarters of one team, mines left out. */
    static Set<Position> cellsOf(MatchState state, String teamId) {
        Set<Position> cells = new HashSet<>();
        state.units().stream().filter(unit -> unit.hp() > 0 && unit.teamId().equals(teamId))
                .forEach(unit -> cells.addAll(cells(unit.position(), unit.width())));
        state.buildings().stream()
                .filter(building -> building.hp() > 0 && building.teamId().equals(teamId)
                        && building.type() != BuildingType.MINE && building.type() != BuildingType.TORCH)
                .forEach(building -> cells.add(building.position()));
        state.headquarters().stream().filter(hq -> hq.hp() > 0 && hq.teamId().equals(teamId))
                .forEach(hq -> cells.add(hq.position()));
        return cells;
    }

    /** Cells of the living units of one team that fight, workers left out. */
    static Set<Position> fighterCellsOf(MatchState state, String teamId) {
        Set<Position> cells = new HashSet<>();
        state.units().stream()
                .filter(unit -> unit.hp() > 0 && unit.teamId().equals(teamId) && !"WORKER".equals(unit.type()))
                .forEach(unit -> cells.addAll(cells(unit.position(), unit.width())));
        return cells;
    }

    static List<Position> cells(Position topLeft, int size) {
        List<Position> cells = new ArrayList<>();
        for (int dy = 0; dy < size; dy++) {
            for (int dx = 0; dx < size; dx++) {
                cells.add(new Position(topLeft.x() + dx, topLeft.y() + dy));
            }
        }
        return cells;
    }

    /** Fewest horizontal plus vertical steps between any two cells, the way attack range is measured. */
    static int distance(List<Position> from, Set<Position> to) {
        int best = Integer.MAX_VALUE;
        for (Position a : from) {
            for (Position b : to) {
                best = Math.min(best, Math.abs(a.x() - b.x()) + Math.abs(a.y() - b.y()));
            }
        }
        return best;
    }

    /** First step of the shortest walk to a cell from which a target is in range; null when there is none. */
    private static Direction search(
            MatchState state, Unit unit, Set<Position> targets, int range, boolean avoidUnits, boolean overMines
    ) {
        Set<Position> blocked = blockedCells(state, unit, avoidUnits, overMines);
        Map<Position, Direction> firstStep = new HashMap<>();
        ArrayDeque<Position> frontier = new ArrayDeque<>();
        frontier.add(unit.position());
        firstStep.put(unit.position(), null);
        while (!frontier.isEmpty()) {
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

    private static Set<Position> blockedCells(MatchState state, Unit mover, boolean avoidUnits, boolean overMines) {
        Set<Position> blocked = new HashSet<>();
        if (!"WORKER".equals(mover.type())) {
            state.resourceNodes().forEach(node -> blocked.add(node.position()));
        }
        state.headquarters().stream().filter(hq -> hq.hp() > 0).forEach(hq -> blocked.add(hq.position()));
        state.buildings().stream()
                .filter(building -> building.hp() > 0 && building.type() != BuildingType.BRIDGE)
                .filter(building -> !overMines || building.type() != BuildingType.MINE)
                .forEach(building -> blocked.add(building.position()));
        if (avoidUnits) {
            state.units().stream().filter(unit -> unit.hp() > 0 && !unit.id().equals(mover.id()))
                    .forEach(unit -> blocked.addAll(cells(unit.position(), unit.width())));
        }
        return blocked;
    }

    private static boolean fits(MatchState state, Position topLeft, int size, Set<Position> blocked) {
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
}
