package com.antcolonywars.core;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class MatchFactory {
    private MatchFactory() {
    }

    public static MatchState create(MatchSetup setup) {
        validate(setup);
        return new MatchState(
                setup.matchId(),
                setup.setupId(),
                setup.rules().version(),
                MatchStatus.RUNNING,
                null,
                0,
                0,
                0,
                setup.mapWidth(),
                setup.mapHeight(),
                setup.teams().stream()
                        .map(team -> team.withStock(setup.rules().startingWood(), setup.rules().startingMeat()))
                        .toList(),
                setup.units(),
                List.of(),
                setup.headquarters(),
                setup.resourceNodes(),
                setup.buildings(),
                List.of(),
                List.of(),
                setup.terrain()
        );
    }

    private static void validate(MatchSetup setup) {
        Terrain.validate(setup.terrain(), setup.mapWidth(), setup.mapHeight());
        List<Position> seeded = new java.util.ArrayList<>();
        setup.headquarters().forEach(hq -> seeded.add(hq.position()));
        setup.resourceNodes().forEach(node -> seeded.add(node.position()));
        setup.buildings().stream()
                .filter(building -> building.type() != BuildingType.BRIDGE)
                .forEach(building -> seeded.add(building.position()));
        for (Unit unit : setup.units()) {
            for (int y = 0; y < unit.height(); y++) {
                for (int x = 0; x < unit.width(); x++) {
                    seeded.add(new Position(unit.position().x() + x, unit.position().y() + y));
                }
            }
        }
        for (Position position : seeded) {
            if (!Terrain.isGround(setup.terrain(), position)) {
                throw new IllegalArgumentException("Starting objects must stand on ground, not at " + position);
            }
        }
        Set<String> teamIds = new HashSet<>();
        for (Team team : setup.teams()) {
            requireUnique(team.id(), teamIds, "team");
        }

        Set<String> entityIds = new HashSet<>();
        Set<Position> occupied = new HashSet<>();
        for (Unit unit : setup.units()) {
            if (unit.displayName().isBlank() || unit.displayName().length() > 32) {
                throw new IllegalArgumentException("Invalid unit display name: " + unit.id());
            }
            validateUnit(unit, setup, teamIds, entityIds, occupied);
        }
        for (Headquarters headquarters : setup.headquarters()) {
            validateEntity(headquarters.id(), headquarters.teamId(), headquarters.position(), headquarters.hp(),
                    setup, teamIds, entityIds, occupied);
        }
        for (ResourceNode resourceNode : setup.resourceNodes()) {
            requireUnique(resourceNode.id(), entityIds, "resource");
            if (!withinBounds(resourceNode.position(), setup.mapWidth(), setup.mapHeight())) {
                throw new IllegalArgumentException("Resource is outside map: " + resourceNode.id());
            }
            if (resourceNode.amount() <= 0) {
                throw new IllegalArgumentException("Seed resource amount must be positive: " + resourceNode.id());
            }
        }
        for (Building building : setup.buildings()) {
            validateEntity(building.id(), building.teamId(), building.position(), building.hp(),
                    setup, teamIds, entityIds, occupied);
        }
        Set<Position> resourceCells = new HashSet<>();
        for (ResourceNode resourceNode : setup.resourceNodes()) {
            boolean blocked = setup.headquarters().stream().anyMatch(hq -> hq.position().equals(resourceNode.position()))
                    || setup.buildings().stream().anyMatch(item -> item.position().equals(resourceNode.position()));
            if (!resourceCells.add(resourceNode.position()) || blocked) {
                throw new IllegalArgumentException("Resource shares a cell with another object: " + resourceNode.id());
            }
        }
    }

    private static void validateUnit(
            Unit unit,
            MatchSetup setup,
            Set<String> teamIds,
            Set<String> entityIds,
            Set<Position> occupied
    ) {
        requireUnique(unit.id(), entityIds, "entity");
        if (!teamIds.contains(unit.teamId())) {
            throw new IllegalArgumentException("Unknown team for entity: " + unit.id());
        }
        if (unit.hp() <= 0) {
            throw new IllegalArgumentException("Seed entity hp must be positive: " + unit.id());
        }
        for (int y = 0; y < unit.height(); y++) {
            for (int x = 0; x < unit.width(); x++) {
                Position cell = new Position(unit.position().x() + x, unit.position().y() + y);
                if (!withinBounds(cell, setup.mapWidth(), setup.mapHeight())) {
                    throw new IllegalArgumentException("Entity is outside map: " + unit.id());
                }
                if (!occupied.add(cell)) {
                    throw new IllegalArgumentException("Multiple entities occupy " + cell);
                }
            }
        }
    }

    private static void validateEntity(
            String id,
            String teamId,
            Position position,
            int hp,
            MatchSetup setup,
            Set<String> teamIds,
            Set<String> entityIds,
            Set<Position> occupied
    ) {
        requireUnique(id, entityIds, "entity");
        if (!teamIds.contains(teamId)) {
            throw new IllegalArgumentException("Unknown team for entity: " + id);
        }
        if (hp <= 0) {
            throw new IllegalArgumentException("Seed entity hp must be positive: " + id);
        }
        if (!withinBounds(position, setup.mapWidth(), setup.mapHeight())) {
            throw new IllegalArgumentException("Entity is outside map: " + id);
        }
        if (!occupied.add(position)) {
            throw new IllegalArgumentException("Multiple entities occupy " + position);
        }
    }

    private static void requireUnique(String id, Set<String> ids, String kind) {
        if (!ids.add(id)) {
            throw new IllegalArgumentException("Duplicate " + kind + " id: " + id);
        }
    }

    private static boolean withinBounds(Position position, int width, int height) {
        return position.x() >= 0 && position.x() < width && position.y() >= 0 && position.y() < height;
    }
}
