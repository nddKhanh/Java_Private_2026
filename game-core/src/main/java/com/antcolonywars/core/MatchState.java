package com.antcolonywars.core;

import java.util.List;
import java.util.Objects;

public record MatchState(
        String matchId,
        String setupId,
        String rulesVersion,
        MatchStatus status,
        String winnerTeamId,
        long revision,
        long eventSequence,
        long simulationTick,
        int mapWidth,
        int mapHeight,
        List<Team> teams,
        List<Unit> units,
        List<String> retiredUnitIds,
        List<Headquarters> headquarters,
        List<ResourceNode> resourceNodes,
        List<Building> buildings,
        List<Projectile> projectiles,
        List<String> processedCommandIds,
        List<String> terrain
) {
    public MatchState {
        Objects.requireNonNull(matchId, "matchId");
        Objects.requireNonNull(setupId, "setupId");
        Objects.requireNonNull(rulesVersion, "rulesVersion");
        Objects.requireNonNull(status, "status");
        teams = List.copyOf(teams);
        units = List.copyOf(units);
        retiredUnitIds = List.copyOf(retiredUnitIds);
        headquarters = List.copyOf(headquarters);
        resourceNodes = List.copyOf(resourceNodes);
        buildings = List.copyOf(buildings);
        projectiles = List.copyOf(projectiles);
        processedCommandIds = List.copyOf(processedCommandIds);
        terrain = terrain == null ? List.of() : List.copyOf(terrain);
    }

    public MatchState(
            String matchId, String setupId, String rulesVersion, MatchStatus status, String winnerTeamId,
            long revision, long eventSequence, long simulationTick, int mapWidth, int mapHeight, List<Team> teams,
            List<Unit> units, List<String> retiredUnitIds, List<Headquarters> headquarters,
            List<ResourceNode> resourceNodes, List<Building> buildings, List<Projectile> projectiles,
            List<String> processedCommandIds
    ) {
        this(matchId, setupId, rulesVersion, status, winnerTeamId, revision, eventSequence, simulationTick,
                mapWidth, mapHeight, teams, units, retiredUnitIds, headquarters, resourceNodes, buildings,
                projectiles, processedCommandIds, List.of());
    }

    /** The same state on other terrain rows. */
    public MatchState withTerrain(List<String> rows) {
        return new MatchState(matchId, setupId, rulesVersion, status, winnerTeamId, revision, eventSequence,
                simulationTick, mapWidth, mapHeight, teams, units, retiredUnitIds, headquarters, resourceNodes,
                buildings, projectiles, processedCommandIds, rows);
    }
}
