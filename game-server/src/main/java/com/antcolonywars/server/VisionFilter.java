package com.antcolonywars.server;

import com.antcolonywars.core.Building;
import com.antcolonywars.core.Headquarters;
import com.antcolonywars.core.MatchState;
import com.antcolonywars.core.Position;
import com.antcolonywars.core.Projectile;
import com.antcolonywars.core.ResourceNode;
import com.antcolonywars.core.Team;
import com.antcolonywars.core.Unit;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Trims a match state to what one faction sees by torchlight.
 * Units, headquarters and buildings of the faction light a circle around their footprint, cut short by whatever
 * blocks light (see Sightlines); anything of another faction outside every lit cell is dropped, and resource amounts
 * there are hidden.
 */
final class VisionFilter {
    private VisionFilter() {
    }

    /**
     * hiddenIds names everything dropped from the state so events about it can be dropped too;
     * dimResourceIds names resource nodes whose amount must not be shown.
     */
    record View(MatchState state, Set<String> hiddenIds, Set<String> dimResourceIds, boolean[][] lit) {
    }

    static View apply(MatchState state, String viewerTeamId, GameProfileProperties.Vision vision) {
        return apply(state, viewerTeamId, vision, false);
    }

    /** allLit: every cell counts as lit, such as when a match against the computer collapses. */
    static View apply(MatchState state, String viewerTeamId, GameProfileProperties.Vision vision, boolean allLit) {
        Set<String> faction = factionTeams(state, viewerTeamId);
        boolean[][] lit = lit(state, faction, vision);
        if (allLit) {
            for (boolean[] row : lit) {
                java.util.Arrays.fill(row, true);
            }
        }
        Set<String> hidden = new HashSet<>();

        List<Unit> units = state.units().stream()
                .filter(unit -> keep(faction.contains(unit.teamId())
                        || seen(lit, unit.position(), unit.width(), unit.height()), unit.id(), hidden))
                .toList();
        List<Headquarters> headquarters = state.headquarters().stream()
                .filter(hq -> keep(faction.contains(hq.teamId()) || seen(lit, hq.position(), 1, 1), hq.id(), hidden))
                .toList();
        List<Building> buildings = state.buildings().stream()
                .filter(building -> keep(faction.contains(building.teamId())
                        || seen(lit, building.position(), 1, 1), building.id(), hidden))
                .toList();
        List<Projectile> projectiles = state.projectiles().stream()
                .filter(projectile -> keep(faction.contains(projectile.teamId())
                        || seen(lit, projectile.position(), 1, 1), projectile.id(), hidden))
                .toList();
        Set<String> dim = state.resourceNodes().stream()
                .filter(node -> !seen(lit, node.position(), 1, 1))
                .map(ResourceNode::id)
                .collect(Collectors.toSet());

        MatchState trimmed = new MatchState(
                state.matchId(), state.setupId(), state.rulesVersion(), state.status(), state.winnerTeamId(),
                state.revision(), state.eventSequence(), state.simulationTick(), state.mapWidth(), state.mapHeight(),
                state.teams(), units, state.retiredUnitIds(), headquarters, state.resourceNodes(), buildings,
                projectiles, state.processedCommandIds(), state.terrain()
        );
        return new View(trimmed, hidden, dim, lit);
    }

    /** lit[y][x] is true when a light source of the given teams reaches the cell past every blocker. */
    static boolean[][] lit(MatchState state, Set<String> teams, GameProfileProperties.Vision vision) {
        boolean[][] lit = new boolean[state.mapHeight()][state.mapWidth()];
        boolean[][] blocked = Sightlines.blockers(state);
        for (Unit unit : state.units()) {
            if (teams.contains(unit.teamId())) {
                Sightlines.light(lit, blocked, unit.position().x(), unit.position().y(), unit.width(), unit.height(),
                        vision.unit(unit.type()));
            }
        }
        for (Headquarters hq : state.headquarters()) {
            if (teams.contains(hq.teamId()) && hq.hp() > 0) {
                Sightlines.light(lit, blocked, hq.position().x(), hq.position().y(), 1, 1,
                        vision.headquartersRadius());
            }
        }
        for (Building building : state.buildings()) {
            if (teams.contains(building.teamId())) {
                Sightlines.light(lit, blocked, building.position().x(), building.position().y(), 1, 1,
                        vision.building(building.type()));
            }
        }
        return lit;
    }

    /**
     * The lit cells row by row as lengths of alternating runs, starting with a dark run that may be 0:
     * a 3-cell map lit only in the middle is [1, 1, 1].
     */
    static List<Integer> runs(boolean[][] lit) {
        List<Integer> runs = new java.util.ArrayList<>();
        boolean current = false;
        int length = 0;
        for (boolean[] row : lit) {
            for (boolean cell : row) {
                if (cell != current) {
                    runs.add(length);
                    current = cell;
                    length = 0;
                }
                length++;
            }
        }
        runs.add(length);
        return runs;
    }

    static Set<String> factionTeams(MatchState state, String teamId) {
        String faction = state.teams().stream()
                .filter(team -> team.id().equals(teamId))
                .map(Team::factionId)
                .findFirst()
                .orElse(teamId);
        Set<String> teams = state.teams().stream()
                .filter(team -> faction.equals(team.factionId()))
                .map(Team::id)
                .collect(Collectors.toCollection(HashSet::new));
        teams.add(teamId);
        return teams;
    }

    private static boolean keep(boolean visible, String id, Set<String> hidden) {
        if (!visible) {
            hidden.add(id);
        }
        return visible;
    }

    private static boolean seen(boolean[][] lit, Position at, int width, int height) {
        if (at == null) {
            return false;
        }
        for (int y = at.y(); y < at.y() + height; y++) {
            for (int x = at.x(); x < at.x() + width; x++) {
                if (y >= 0 && y < lit.length && x >= 0 && x < lit[y].length && lit[y][x]) {
                    return true;
                }
            }
        }
        return false;
    }
}
