package com.antcolonywars.server;

import com.antcolonywars.core.Building;
import com.antcolonywars.core.BuildingType;
import com.antcolonywars.core.MatchState;
import com.antcolonywars.core.Team;
import com.antcolonywars.core.Unit;

import java.util.List;
import java.util.Set;

/**
 * When a tutorial step is done, judged by what the map shows rather than by which commands were sent.
 * Every field that is set must hold; when any is set, at least one of its conditions must hold too.
 */
public record TutorialCondition(
        UnitCount unitCount,
        String buildingDone,
        ResourceAtLeast resource,
        Rejected rejected,
        UnitInArea unitInArea,
        List<String> destroyed,
        Integer unitsLost,
        Boolean mineExploded,
        Boolean winner,
        List<TutorialCondition> any
) {
    /** Living units of the player of the listed types, such as "MELEE,RANGED", or of any type when type is empty. */
    public record UnitCount(String type, int min) {
    }

    public record ResourceAtLeast(String type, int min) {
    }

    /** A command of the player failed on its turn during this step. */
    public record Rejected(String action, String error) {
    }

    /** At least min living units of the player of the type (any when empty) inside the area; min defaults to 1. */
    public record UnitInArea(TutorialScenario.Area area, String type, Integer min) {
        int least() {
            return min == null ? 1 : min;
        }
    }

    /** What happened since the step started, besides the current state. */
    public record Facts(
            MatchState state,
            String playerTeamId,
            Set<String> rejections,
            int unitsLost,
            int minesExploded
    ) {
        static String rejection(String action, String error) {
            return action + ":" + error;
        }
    }

    public boolean holds(Facts facts) {
        MatchState state = facts.state();
        String player = facts.playerTeamId();
        if (unitCount != null && playerUnits(state, player, unitCount.type()).size() < unitCount.min()) {
            return false;
        }
        if (buildingDone != null && state.buildings().stream().noneMatch(building -> building.teamId().equals(player)
                && building.type() == BuildingType.valueOf(buildingDone) && building.hp() > 0
                && !building.constructing())) {
            return false;
        }
        if (resource != null && stock(team(state, player), resource.type()) < resource.min()) {
            return false;
        }
        if (rejected != null && !facts.rejections().contains(Facts.rejection(rejected.action(), rejected.error()))) {
            return false;
        }
        if (unitInArea != null && playerUnits(state, player, unitInArea.type()).stream()
                .filter(unit -> unitInArea.area().contains(unit.position().x(), unit.position().y()))
                .count() < unitInArea.least()) {
            return false;
        }
        if (destroyed != null && destroyed.stream().anyMatch(id -> standing(state, id))) {
            return false;
        }
        if (unitsLost != null && facts.unitsLost() < unitsLost) {
            return false;
        }
        if (Boolean.TRUE.equals(mineExploded) && facts.minesExploded() == 0) {
            return false;
        }
        if (Boolean.TRUE.equals(winner) && !player.equals(state.winnerTeamId())) {
            return false;
        }
        return any == null || any.isEmpty() || any.stream().anyMatch(condition -> condition.holds(facts));
    }

    static List<Unit> playerUnits(MatchState state, String teamId, String type) {
        return state.units().stream()
                .filter(unit -> unit.hp() > 0 && unit.teamId().equals(teamId))
                .filter(unit -> type == null || type.isBlank() || List.of(type.split(",")).contains(unit.type()))
                .toList();
    }

    static boolean standing(MatchState state, String id) {
        return state.units().stream().anyMatch(unit -> unit.id().equals(id) && unit.hp() > 0)
                || state.buildings().stream().anyMatch(building -> building.id().equals(id) && building.hp() > 0)
                || state.headquarters().stream().anyMatch(hq -> hq.id().equals(id) && hq.hp() > 0);
    }

    static long enemyMines(MatchState state, String playerTeamId) {
        return state.buildings().stream()
                .filter(building -> building.type() == BuildingType.MINE && building.hp() > 0)
                .map(Building::teamId)
                .filter(team -> !team.equals(playerTeamId))
                .count();
    }

    private static Team team(MatchState state, String teamId) {
        return state.teams().stream().filter(team -> team.id().equals(teamId)).findFirst().orElseThrow();
    }

    private static int stock(Team team, String type) {
        return switch (type) {
            case "WOOD" -> team.wood();
            case "MEAT" -> team.meat();
            case "SULFUR" -> team.sulfur();
            default -> throw new IllegalArgumentException("Unknown resource: " + type);
        };
    }
}
