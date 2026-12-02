package com.antcolonywars.core;

import java.util.ArrayList;
import java.util.List;

public final class GameEngine {
    /** Recent client command IDs kept for duplicate detection; tick IDs are not stored. */
    static final int RECENT_COMMAND_ID_LIMIT = 1024;

    public ApplyResult apply(MatchState state, GameCommand command, RuleSet rules) {
        if (command instanceof GetStateCommand) {
            return ApplyResult.success(state, List.of());
        }

        ActionCommand action = (ActionCommand) command;
        if (state.status() == MatchStatus.FINISHED) {
            return ApplyResult.failure(state, ErrorCode.MATCH_FINISHED);
        }
        if (state.processedCommandIds().contains(action.commandId())) {
            return ApplyResult.failure(state, ErrorCode.DUPLICATE_COMMAND);
        }
        if (action instanceof InvalidActionCommand) {
            return ApplyResult.failure(state, ErrorCode.INVALID_COMMAND);
        }
        if (action instanceof TickCommand tick) {
            return applyTick(state, tick, rules);
        }
        if (action instanceof SpawnCommand spawn) {
            return applySpawn(state, spawn, rules);
        }
        if (action instanceof CompleteCommand complete) {
            return applyComplete(state, complete, rules);
        }

        if (action instanceof AutoHarvestCommand auto) {
            return apply(state, nextHarvestStep(state, auto), rules);
        }

        Unit actor = findUnit(state, action.unitId());
        if (actor == null || actor.hp() == 0) {
            return ApplyResult.failure(state, ErrorCode.UNIT_NOT_FOUND);
        }
        if (!actor.teamId().equals(action.actorTeamId())) {
            return ApplyResult.failure(state, ErrorCode.NOT_OWNER);
        }
        if ((action instanceof HarvestCommand || action instanceof BuildCommand)
                && !UnitType.WORKER.name().equals(actor.type())) {
            return ApplyResult.failure(state, ErrorCode.WORKER_ONLY);
        }
        if (action instanceof HarvestCommand harvest) {
            return applyHarvest(state, actor, harvest, rules);
        }
        if (action instanceof BuildCommand build) {
            return applyBuild(state, actor, build, rules);
        }
        if (action instanceof MoveCommand move) {
            return applyMove(state, actor, move, rules);
        }
        if (action instanceof WaitCommand wait) {
            return accept(state, state.units(), state.retiredUnitIds(), state.headquarters(), state.status(),
                    state.resourceNodes(), state.buildings(), state.teams(), state.projectiles(),
                    state.winnerTeamId(), wait, null);
        }
        return applyAttack(state, actor, (AttackCommand) action, rules);
    }

    private ApplyResult applySpawn(MatchState state, SpawnCommand command, RuleSet rules) {
        if (command.unitId().isBlank() || entityIdExists(state, command.unitId())
                || state.retiredUnitIds().contains(command.unitId())) {
            return ApplyResult.failure(state, ErrorCode.ENTITY_ID_TAKEN);
        }
        String displayName = command.displayName().trim();
        if (displayName.isEmpty() || displayName.length() > 32) {
            return ApplyResult.failure(state, ErrorCode.INVALID_DISPLAY_NAME);
        }
        try {
            UnitType.valueOf(command.unitType());
        } catch (IllegalArgumentException exception) {
            return ApplyResult.failure(state, ErrorCode.INVALID_UNIT_TYPE);
        }
        long teamUnitCount = state.units().stream()
                .filter(unit -> unit.teamId().equals(command.actorTeamId()))
                .count();
        if (teamUnitCount >= rules.maxUnitsPerTeam()) {
            return ApplyResult.failure(state, ErrorCode.UNIT_LIMIT_REACHED);
        }
        UnitType unitType = UnitType.valueOf(command.unitType());
        ProductionSource source = productionSource(state, command);
        if (source == null) {
            return ApplyResult.failure(state, ErrorCode.PRODUCTION_SOURCE_NOT_FOUND);
        }
        if (!source.teamId().equals(command.actorTeamId()) || !source.supports(unitType)) {
            return ApplyResult.failure(state, ErrorCode.INVALID_PRODUCTION_SOURCE);
        }
        Cost cost = rules.unitCost(unitType);
        Team team = findTeam(state, command.actorTeamId());
        if (!cost.affordableBy(team)) {
            return ApplyResult.failure(state, ErrorCode.INSUFFICIENT_RESOURCES);
        }
        RuleSet.UnitStats stats = rules.unit(unitType);
        int footprint = stats.size();
        Position destination = adjacentPosition(
                source.position(), 1, 1, footprint, footprint, command.direction()
        );
        List<Position> destinationCells = cells(destination, footprint, footprint);
        if (!withinBounds(state, destinationCells)) {
            return ApplyResult.failure(state, ErrorCode.OUT_OF_BOUNDS);
        }
        if (!walkable(state, destinationCells)) {
            return ApplyResult.failure(state, ErrorCode.TERRAIN_BLOCKED);
        }
        if (isOccupied(state, destinationCells, null) || destinationCells.stream()
                .anyMatch(cell -> buildingAt(state.buildings(), cell, BuildingType.MINE) != null)) {
            return ApplyResult.failure(state, ErrorCode.CELL_OCCUPIED);
        }

        List<Unit> units = new ArrayList<>(state.units());
        units.add(new Unit(
                command.unitId(), displayName, command.actorTeamId(), command.unitType(), destination,
                stats.hp(), command.direction(), footprint, footprint
        ));
        List<Team> teams = replaceTeam(state.teams(), team.spend(cost));
        List<Building> buildings = putOutTorches(state, state.buildings(), destinationCells, command.actorTeamId());
        return accept(state, units, state.retiredUnitIds(), state.headquarters(), state.status(),
                state.resourceNodes(), buildings, teams, state.projectiles(),
                state.winnerTeamId(), command, null);
    }

    private ApplyResult applyComplete(MatchState state, CompleteCommand command, RuleSet rules) {
        Building building = state.buildings().stream()
                .filter(item -> item.id().equals(command.buildingId()) && item.hp() > 0 && item.constructing())
                .findFirst()
                .orElse(null);
        if (building == null) {
            return ApplyResult.failure(state, ErrorCode.TARGET_NOT_FOUND);
        }
        Building finished = building.finish(rules.building(building.type()).scaffoldHp());
        return accept(state, state.units(), state.retiredUnitIds(), state.headquarters(), state.status(),
                state.resourceNodes(), replaceBuilding(state.buildings(), finished), state.teams(), state.projectiles(),
                state.winnerTeamId(), command, building.id());
    }

    /**
     * What an automatic harvest does now: HARVEST on a mine that still holds something, otherwise one MOVE toward the
     * nearest free mine in reach. Without one it is a HARVEST, which fails the way a manual one does.
     */
    ActionCommand nextHarvestStep(MatchState state, AutoHarvestCommand command) {
        HarvestCommand harvest = new HarvestCommand(command.commandId(), command.actorTeamId(), command.unitId());
        Unit worker = findUnit(state, command.unitId());
        if (worker == null || worker.hp() == 0 || !worker.teamId().equals(command.actorTeamId())
                || !UnitType.WORKER.name().equals(worker.type()) || onResource(state, List.of(worker.position()))) {
            return harvest;
        }
        Direction step = stepToMine(state, worker);
        return step == null ? harvest : new MoveCommand(
                command.commandId() + ":go:" + state.revision(), command.actorTeamId(), command.unitId(), step
        );
    }

    /** First step of the shortest walk to a free mine within reach, around units and own land mines; null without one. */
    private Direction stepToMine(MatchState state, Unit worker) {
        java.util.Set<Position> goals = new java.util.HashSet<>();
        state.resourceNodes().stream()
                .filter(node -> node.amount() > 0
                        && chebyshev(cells(worker), List.of(node.position())) <= AutoHarvestCommand.REACH)
                .forEach(node -> goals.add(node.position()));
        java.util.Map<Position, Direction> firstStep = new java.util.HashMap<>();
        java.util.ArrayDeque<Position> open = new java.util.ArrayDeque<>(List.of(worker.position()));
        while (!goals.isEmpty() && !open.isEmpty()) {
            Position from = open.poll();
            for (Direction direction : Direction.values()) {
                Position next = from.move(direction);
                List<Position> cell = List.of(next);
                // A detour may leave the reach a little, such as around a rock.
                if (next.equals(worker.position()) || firstStep.containsKey(next)
                        || chebyshev(cells(worker), cell) > AutoHarvestCommand.REACH + 2
                        || !withinBounds(state, cell) || !walkable(state, cell)
                        || isOccupied(state, cell, worker.id()) || ownLandMine(state, next, worker.teamId())) {
                    continue;
                }
                firstStep.put(next, firstStep.getOrDefault(from, direction));
                if (goals.contains(next)) {
                    return firstStep.get(next);
                }
                open.add(next);
            }
        }
        return null;
    }

    private boolean ownLandMine(MatchState state, Position cell, String teamId) {
        Building mine = buildingAt(state.buildings(), cell, BuildingType.MINE);
        return mine != null && sameFaction(state, mine.teamId(), teamId);
    }

    private ApplyResult applyHarvest(MatchState state, Unit actor, HarvestCommand command, RuleSet rules) {
        ResourceNode resource = state.resourceNodes().stream()
                .filter(node -> distance(cells(actor), List.of(node.position())) <= rules.harvestRange())
                .filter(node -> node.amount() > 0)
                .findFirst()
                .orElse(null);
        if (resource == null) {
            boolean hasNodeInRange = state.resourceNodes().stream()
                    .anyMatch(node -> distance(cells(actor), List.of(node.position())) <= rules.harvestRange());
            return ApplyResult.failure(state, hasNodeInRange
                    ? ErrorCode.RESOURCE_DEPLETED
                    : ErrorCode.RESOURCE_NOT_FOUND);
        }
        int quantity = Math.min(rules.harvestAmount(), resource.amount());
        List<ResourceNode> resources = replaceResource(state.resourceNodes(), resource.harvest(quantity));
        Team team = findTeam(state, actor.teamId());
        List<Team> teams = replaceTeam(state.teams(), team.gain(resource.type(), quantity));
        return accept(state, state.units(), state.retiredUnitIds(), state.headquarters(), state.status(),
                resources, state.buildings(), teams, state.projectiles(), state.winnerTeamId(), command, resource.id());
    }

    private ApplyResult applyBuild(MatchState state, Unit actor, BuildCommand command, RuleSet rules) {
        if (command.buildingType() == BuildingType.ROCK) {
            return ApplyResult.failure(state, ErrorCode.BUILDING_TYPE_UNSUPPORTED);
        }
        if (command.buildingId().isBlank() || entityIdExists(state, command.buildingId())) {
            return ApplyResult.failure(state, ErrorCode.BUILDING_ID_TAKEN);
        }
        Cost cost = rules.buildingCost(command.buildingType());
        Team team = findTeam(state, actor.teamId());
        if (!cost.affordableBy(team)) {
            return ApplyResult.failure(state, ErrorCode.INSUFFICIENT_RESOURCES);
        }
        Position destination = adjacentPosition(
                actor.position(), actor.width(), actor.height(), 1, 1, command.direction()
        );
        List<Position> destinationCells = List.of(destination);
        if (!withinBounds(state, destinationCells) || isOccupied(state, destinationCells, actor.id())
                || findBuildingAt(state.buildings(), destination) != null
                || onResource(state, destinationCells)) {
            return ApplyResult.failure(state, ErrorCode.INVALID_BUILD_POSITION);
        }
        char terrain = Terrain.at(state.terrain(), destination);
        if (command.buildingType() == BuildingType.BRIDGE ? terrain != Terrain.RIVER : terrain != Terrain.GROUND) {
            return ApplyResult.failure(state, ErrorCode.INVALID_BUILD_POSITION);
        }
        RuleSet.BuildingStats stats = rules.building(command.buildingType());
        Building building = new Building(
                command.buildingId(), actor.teamId(), command.buildingType(), destination,
                stats.scaffoldHp(), stats.hp(), true
        );
        List<Building> buildings = new ArrayList<>(state.buildings());
        buildings.add(building);
        List<Team> teams = replaceTeam(state.teams(), team.spend(cost));
        return accept(state, state.units(), state.retiredUnitIds(), state.headquarters(), state.status(),
                state.resourceNodes(), buildings, teams, state.projectiles(), state.winnerTeamId(), command, building.id());
    }

    private ApplyResult applyMove(MatchState state, Unit actor, MoveCommand command, RuleSet rules) {
        Position destination = actor.position().move(command.direction());
        List<Position> destinationCells = cells(destination, actor.width(), actor.height());
        if (!withinBounds(state, destinationCells)) {
            return ApplyResult.failure(state, ErrorCode.OUT_OF_BOUNDS);
        }
        if (!walkable(state, destinationCells)) {
            return ApplyResult.failure(state, ErrorCode.TERRAIN_BLOCKED);
        }
        if (isOccupied(state, destinationCells, actor.id())) {
            return ApplyResult.failure(state, ErrorCode.CELL_OCCUPIED);
        }
        Unit moved = actor.moveTo(destination, command.direction());
        List<Projectile> projectiles = new ArrayList<>();
        for (Projectile projectile : state.projectiles()) {
            if (destinationCells.contains(projectile.position())
                    && !sameFaction(state, projectile.teamId(), actor.teamId())) {
                moved = moved.takeDamage(projectile.damage());
            } else {
                projectiles.add(projectile);
            }
        }
        List<Unit> units = state.units();
        List<String> retiredUnitIds = state.retiredUnitIds();
        if (moved.hp() == 0) {
            units = removeUnit(units, moved.id());
            retiredUnitIds = new ArrayList<>(retiredUnitIds);
            retiredUnitIds.add(moved.id());
        } else {
            units = replaceUnit(units, moved);
        }
        List<Building> standing = moved.hp() == 0 ? state.buildings()
                : putOutTorches(state, state.buildings(), destinationCells, actor.teamId());
        Impact impact = new Impact(state, units, retiredUnitIds, standing, state.headquarters());
        String explodedMineId = null;
        for (Position cell : destinationCells) {
            Building mine = buildingAt(impact.buildings, cell, BuildingType.MINE);
            if (mine != null) {
                impact.explode(mine, rules.building(BuildingType.MINE).damage());
                explodedMineId = mine.id();
            }
        }
        return accept(state, impact.units, impact.retiredUnitIds, impact.headquarters, impact.status,
                state.resourceNodes(), impact.buildings, state.teams(), projectiles,
                impact.winnerTeamId, command, explodedMineId);
    }

    private ApplyResult applyAttack(MatchState state, Unit actor, AttackCommand command, RuleSet rules) {
        int range = rules.attackRangeFor(actor.type());
        List<Position> actorCells = cells(actor);
        // A reach of one cell takes in the diagonal neighbors too; longer reaches count steps along the grid.
        java.util.function.ToIntFunction<List<Position>> reach = range <= 1
                ? targetCells -> chebyshev(actorCells, targetCells)
                : targetCells -> distance(actorCells, targetCells);
        AttackTarget target;
        if (command.direction() != null) {
            target = closestTarget(attackCandidates(state, actor,
                    targetCells -> distanceInDirection(actorCells, targetCells, command.direction())), range);
        } else if (command.target() != null) {
            target = closestTarget(attackCandidates(state, actor, reach).stream()
                    .filter(candidate -> candidate.cells().contains(command.target()))
                    .toList(), range);
        } else {
            // Targets behind rock are left out, so a bot never keeps shooting at a wall.
            List<AttackTarget> enemies = attackCandidates(state, actor, reach).stream()
                    .filter(candidate -> !candidate.explicitOnly())
                    .filter(candidate -> candidate.distance() >= 1 && candidate.distance() <= range)
                    .filter(candidate -> clearShot(state, actorCells, candidate, actor.position()))
                    .toList();
            if (splashes(actor)) {
                SplashAim aim = bestSplash(enemies, actor.position());
                if (aim != null) {
                    return fire(state, actor, command, rules, aim.target(), aim.cell(), aim.block());
                }
            }
            target = closestTarget(enemies.stream().filter(AttackTarget::unit).toList(), range);
            if (target == null) {
                target = closestTarget(enemies, range);
            }
            if (target == null) {
                // Nobody in range: the bot stands still for this tick instead of failing.
                return accept(state, state.units(), state.retiredUnitIds(), state.headquarters(), state.status(),
                        state.resourceNodes(), state.buildings(), state.teams(), state.projectiles(),
                        state.winnerTeamId(), command, null);
            }
        }
        if (target == null) {
            return ApplyResult.failure(state, ErrorCode.TARGET_NOT_FOUND);
        }
        if (target.rock() && !breaksRocks(actor)) {
            return ApplyResult.failure(state, ErrorCode.ROCK_NEEDS_WORKER_OR_SIEGE);
        }

        Position targetCell = command.target() != null ? command.target() : closestCell(target.cells(), actor.position());
        // An aimed bolt lands with the chosen cell in the lower left of its four.
        return fire(state, actor, command, rules, target, targetCell,
                splashes(actor) ? splashBlock(targetCell) : List.of());
    }

    private ApplyResult fire(
            MatchState state, Unit actor, AttackCommand command, RuleSet rules, AttackTarget target, Position targetCell,
            List<Position> splash
    ) {
        List<Projectile> projectiles = new ArrayList<>(state.projectiles());
        RuleSet.UnitStats stats = rules.unit(actor.type());
        projectiles.add(new Projectile(
                "projectile:" + command.commandId(), actor.teamId(), actor.id(), target.id(),
                closestCell(cells(actor), targetCell), targetCell, stats.damage(), stats.damage() * stats.buildingBonus()
        ).withSplash(splash));
        return accept(state, state.units(), state.retiredUnitIds(), state.headquarters(), state.status(),
                state.resourceNodes(), state.buildings(), state.teams(), projectiles,
                state.winnerTeamId(), command, target.id());
    }

    /** The bolt of a siege engine hurts every enemy in a block of 2x2 cells. */
    private static boolean splashes(Unit actor) {
        return UnitType.SIEGE.name().equals(actor.type());
    }

    /** The 2x2 block whose lower left cell is given. */
    private List<Position> splashBlock(Position lowerLeft) {
        return cells(new Position(lowerLeft.x(), lowerLeft.y() - 1), 2, 2);
    }

    private record SplashAim(AttackTarget target, Position cell, List<Position> block) {
    }

    /** The block that catches the most of the given enemies, fighters before all else; null without enemies. */
    private SplashAim bestSplash(List<AttackTarget> enemies, Position from) {
        SplashAim best = null;
        int bestScore = 0;
        int bestDistance = Integer.MAX_VALUE;
        for (AttackTarget enemy : enemies) {
            for (Position cell : enemy.cells()) {
                for (int dx = -1; dx <= 0; dx++) {
                    for (int dy = 0; dy <= 1; dy++) {
                        List<Position> block = splashBlock(new Position(cell.x() + dx, cell.y() + dy));
                        int score = 0;
                        for (AttackTarget other : enemies) {
                            if (other.cells().stream().anyMatch(block::contains)) {
                                score += other.unit() ? 10 : 1;
                            }
                        }
                        if (score > bestScore || score == bestScore && enemy.distance() < bestDistance) {
                            bestScore = score;
                            bestDistance = enemy.distance();
                            List<Position> seen = enemy.cells().stream().filter(block::contains).toList();
                            best = new SplashAim(enemy, closestCell(seen, from), block);
                        }
                    }
                }
            }
        }
        return best;
    }

    /** True when neither blocked terrain nor a rock other than the target itself stops a shot at it. */
    private boolean clearShot(MatchState state, List<Position> from, AttackTarget target, Position actorPosition) {
        Position to = closestCell(target.cells(), actorPosition);
        Position muzzle = closestCell(from, to);
        if (muzzle.equals(to)) {
            return true;
        }
        Projectile shot = new Projectile("clear", "", "", target.id(), muzzle, to, 1);
        while (true) {
            Position next = shot.nextPosition();
            if (target.cells().contains(next)) {
                return true;
            }
            Building building = findBuildingAt(state.buildings(), next);
            if (Terrain.at(state.terrain(), next) == Terrain.BLOCKED
                    || building != null && building.type() == BuildingType.ROCK) {
                return false;
            }
            if (shot.reachesDestinationNext()) {
                return true;
            }
            shot = shot.moveNext();
        }
    }

    /** Workers, swordsmen and archers: the units a mine kills outright. */
    private static boolean onFoot(Unit unit) {
        return UnitType.WORKER.name().equals(unit.type()) || UnitType.MELEE.name().equals(unit.type())
                || UnitType.RANGED.name().equals(unit.type());
    }

    /** Workers and siege engines are the only units that can break a rock. */
    private static boolean breaksRocks(Unit actor) {
        return UnitType.WORKER.name().equals(actor.type()) || UnitType.SIEGE.name().equals(actor.type());
    }

    /**
     * Everything the actor may shoot, with its distance as measured by the given function:
     * units, headquarters and buildings of other factions (never mines; torches only when aimed at), any bridge
     * when the actor is a worker,
     * and every rock. A rock is listed for every actor so aiming at one is refused instead of shooting past it;
     * bridges, torches and rocks are only hit when aimed at, except that a worker's plain hit() picks rocks too.
     */
    private List<AttackTarget> attackCandidates(
            MatchState state, Unit actor, java.util.function.ToIntFunction<List<Position>> distanceTo
    ) {
        List<AttackTarget> targets = new ArrayList<>();
        state.units().stream()
                .filter(unit -> unit.hp() > 0 && !unit.id().equals(actor.id())
                        && !sameFaction(state, actor.teamId(), unit.teamId()))
                .forEach(unit -> targets.add(new AttackTarget(
                        unit.id(), unit.teamId(), cells(unit), distanceTo.applyAsInt(cells(unit)), true, false)));
        state.headquarters().stream()
                .filter(headquarters -> headquarters.hp() > 0 && !sameFaction(state, actor.teamId(), headquarters.teamId()))
                .forEach(headquarters -> targets.add(new AttackTarget(
                        headquarters.id(), headquarters.teamId(), List.of(headquarters.position()),
                        distanceTo.applyAsInt(List.of(headquarters.position())), false, false)));
        boolean worker = UnitType.WORKER.name().equals(actor.type());
        state.buildings().stream()
                .filter(building -> building.hp() > 0 && building.type() != BuildingType.MINE)
                .filter(building -> switch (building.type()) {
                    case BRIDGE -> worker;
                    case ROCK -> true;
                    default -> !sameFaction(state, actor.teamId(), building.teamId());
                })
                .forEach(building -> targets.add(new AttackTarget(
                        building.id(), building.teamId(), List.of(building.position()),
                        distanceTo.applyAsInt(List.of(building.position())), false,
                        building.type() == BuildingType.BRIDGE || building.type() == BuildingType.TORCH
                                || building.type() == BuildingType.ROCK && !worker,
                        building.type() == BuildingType.ROCK)));
        return targets;
    }

    private AttackTarget closestTarget(List<AttackTarget> targets, int range) {
        return targets.stream()
                .filter(target -> target.distance() >= 1 && target.distance() <= range)
                .min(java.util.Comparator.comparingInt(AttackTarget::distance).thenComparing(AttackTarget::id))
                .orElse(null);
    }

    private int distanceInDirection(
            List<Position> sourceCells, List<Position> targetCells, Direction direction
    ) {
        return sourceCells.stream()
                .flatMapToInt(source -> targetCells.stream()
                        .filter(target -> switch (direction) {
                            case RIGHT -> target.y() == source.y() && target.x() > source.x();
                            case LEFT -> target.y() == source.y() && target.x() < source.x();
                            case DOWN -> target.x() == source.x() && target.y() > source.y();
                            case UP -> target.x() == source.x() && target.y() < source.y();
                        })
                        .mapToInt(source::manhattanDistance))
                .min()
                .orElse(Integer.MAX_VALUE);
    }

    private ApplyResult applyTick(MatchState state, TickCommand command, RuleSet rules) {
        List<Unit> units = state.units();
        List<String> retiredUnitIds = state.retiredUnitIds();
        List<Headquarters> headquarters = state.headquarters();
        List<Building> buildings = state.buildings();
        List<Projectile> remaining = new ArrayList<>();
        MatchStatus status = state.status();
        String winnerTeamId = state.winnerTeamId();

        List<Projectile> active = new ArrayList<>(state.projectiles());
        active.addAll(towerProjectiles(state, command, rules));
        // Each shot covers up to projectileCellsPerTick cells of its path per tick and stops at the first thing it hits.
        flight:
        for (Projectile flying : active) {
            Projectile projectile = flying;
            for (int step = 0; step < rules.projectileCellsPerTick(); step++) {
                Position next = projectile.nextPosition();
                if (Terrain.at(state.terrain(), next) == Terrain.BLOCKED) {
                    continue flight;
                }
                // Boss shots only hurt units.
                boolean unitsOnly = projectile.id().startsWith("projectile:boss:");
                Building blockingBuilding = findBuildingAt(buildings, next);
                if (blockingBuilding != null && blockingBuilding.type() == BuildingType.ROCK
                        && !blockingBuilding.id().equals(projectile.targetId())) {
                    // A rock stops every shot; it only takes damage from the one aimed at it.
                    continue flight;
                }
                blockingBuilding = unitsOnly ? null : blockingBuilding;
                boolean hits = blockingBuilding != null && switch (blockingBuilding.type()) {
                    case MINE -> false;
                    case BRIDGE, ROCK, TORCH -> blockingBuilding.id().equals(projectile.targetId());
                    default -> !sameFaction(state, projectile.teamId(), blockingBuilding.teamId());
                };
                if (!projectile.splash().isEmpty() && (hits || projectile.reachesDestinationNext()
                        || enemyHeadquartersAt(state, headquarters, next, projectile)
                        || enemyUnitAt(state, units, next, projectile))) {
                    Impact impact = new Impact(state, units, retiredUnitIds, buildings, headquarters);
                    impact.splash(projectile, projectile.splash().contains(next) ? projectile.splash() : splashBlock(next));
                    units = impact.units;
                    retiredUnitIds = impact.retiredUnitIds;
                    buildings = impact.buildings;
                    headquarters = impact.headquarters;
                    if (impact.status == MatchStatus.FINISHED) {
                        status = impact.status;
                        winnerTeamId = impact.winnerTeamId;
                        remaining.clear();
                        break flight;
                    }
                    continue flight;
                }
                if (hits) {
                    Building damaged = blockingBuilding.takeDamage(projectile.buildingDamage());
                    buildings = damaged.hp() == 0
                            ? removeBuilding(buildings, damaged.id())
                            : replaceBuilding(buildings, damaged);
                    if (damaged.hp() == 0 && damaged.type() == BuildingType.BRIDGE) {
                        Impact drowning = new Impact(state, units, retiredUnitIds, buildings, headquarters);
                        drowning.drownAt(damaged.position());
                        units = drowning.units;
                        retiredUnitIds = drowning.retiredUnitIds;
                    }
                    continue flight;
                }
                Headquarters blockingHeadquarters = unitsOnly ? null : findHeadquartersAt(headquarters, next);
                if (blockingHeadquarters != null
                        && !sameFaction(state, projectile.teamId(), blockingHeadquarters.teamId())) {
                    Headquarters damaged = blockingHeadquarters.takeDamage(projectile.buildingDamage());
                    headquarters = replaceHeadquarters(headquarters, damaged);
                    if (damaged.hp() == 0 && hasSingleActiveFaction(state.teams(), headquarters)) {
                        status = MatchStatus.FINISHED;
                        winnerTeamId = firstActiveTeamId(headquarters);
                        remaining.clear();
                        break flight;
                    }
                    continue flight;
                }
                Unit blockingUnit = findUnitAt(units, next);
                if (blockingUnit != null && !sameFaction(state, projectile.teamId(), blockingUnit.teamId())) {
                    Unit damaged = blockingUnit.takeDamage(projectile.damage());
                    if (damaged.hp() == 0) {
                        units = removeUnit(units, damaged.id());
                        retiredUnitIds = new ArrayList<>(retiredUnitIds);
                        retiredUnitIds.add(damaged.id());
                    } else {
                        units = replaceUnit(units, damaged);
                    }
                    continue flight;
                }
                if (projectile.reachesDestinationNext()) {
                    continue flight;
                }
                projectile = projectile.moveNext();
            }
            remaining.add(projectile);
        }

        if (status != MatchStatus.FINISHED && state.simulationTick() % rules.boss().ticksPerAction() == 0) {
            MatchState interim = new MatchState(
                    state.matchId(), state.setupId(), state.rulesVersion(), status, winnerTeamId, state.revision(),
                    state.eventSequence(), state.simulationTick(), state.mapWidth(), state.mapHeight(), state.teams(),
                    units, retiredUnitIds, headquarters, state.resourceNodes(), buildings, remaining,
                    state.processedCommandIds(), state.terrain()
            );
            Impact impact = new Impact(interim, units, retiredUnitIds, buildings, headquarters);
            for (Unit boss : units) {
                if (UnitType.BOSS.name().equals(boss.type())) {
                    bossTurn(interim, impact, remaining, boss, command, rules);
                }
            }
            units = impact.units;
            retiredUnitIds = impact.retiredUnitIds;
            buildings = impact.buildings;
            headquarters = impact.headquarters;
            status = impact.status;
            winnerTeamId = impact.winnerTeamId;
        }

        return accept(state, units, retiredUnitIds, headquarters, status, state.resourceNodes(), buildings,
                state.teams(), remaining, winnerTeamId, command, null);
    }

    /**
     * One action of a boss: hit a unit next to it in a straight line, otherwise step toward the nearest unit
     * within its aggro range, otherwise walk back to the cell it guards and stand there.
     * It never targets buildings or headquarters.
     */
    private void bossTurn(
            MatchState state, Impact impact, List<Projectile> projectiles, Unit boss, TickCommand command, RuleSet rules
    ) {
        Unit current = findUnit(impact.units, boss.id());
        if (current == null || current.hp() == 0) {
            return;
        }
        Unit target = bossTarget(state, impact.units, current, rules);
        if (target == null) {
            if (current.home() != null && !current.home().equals(current.position())) {
                stepBoss(state, impact, current, List.of(current.home()), rules);
            }
            return;
        }
        for (Direction direction : Direction.values()) {
            if (distanceInDirection(cells(current), cells(target), direction) == 1) {
                Position targetCell = closestCell(cells(target), current.position());
                projectiles.add(new Projectile(
                        "projectile:boss:" + current.id() + ":" + command.commandId(), current.teamId(), current.id(),
                        target.id(), closestCell(cells(current), targetCell), targetCell,
                        rules.attackDamageFor(current.type())
                ));
                return;
            }
        }
        stepBoss(state, impact, current, cells(target), rules);
    }

    /** Moves a boss one cell closer to the goal cells when a free cell is closer; a mine under it explodes. */
    private void stepBoss(MatchState state, Impact impact, Unit current, List<Position> goal, RuleSet rules) {
        boolean home = goal.size() == 1 && goal.getFirst().equals(current.home());
        List<Position> from = home ? List.of(current.position()) : cells(current);
        int best = distance(from, goal);
        Direction chosen = null;
        MatchState moving = withUnits(state, impact);
        for (Direction direction : Direction.values()) {
            Position next = current.position().move(direction);
            List<Position> nextCells = cells(next, current.width(), current.height());
            if (!withinBounds(state, nextCells) || !walkable(moving, nextCells)
                    || isOccupied(moving, nextCells, current.id())) {
                continue;
            }
            int score = distance(home ? List.of(next) : nextCells, goal);
            if (score < best) {
                best = score;
                chosen = direction;
            }
        }
        if (chosen == null) {
            return;
        }
        Unit moved = current.moveTo(current.position().move(chosen), chosen);
        impact.units = replaceUnit(impact.units, moved);
        impact.buildings = putOutTorches(state, impact.buildings, cells(moved), moved.teamId());
        for (Position cell : cells(moved)) {
            Building mine = buildingAt(impact.buildings, cell, BuildingType.MINE);
            if (mine != null) {
                impact.explode(mine, rules.building(BuildingType.MINE).damage());
            }
        }
    }

    /** Nearest living unit of another faction whose footprint comes within the aggro range of the boss. */
    private Unit bossTarget(MatchState state, List<Unit> units, Unit boss, RuleSet rules) {
        return units.stream()
                .filter(unit -> unit.hp() > 0 && !unit.id().equals(boss.id()))
                .filter(unit -> !sameFaction(state, unit.teamId(), boss.teamId()))
                .filter(unit -> chebyshev(cells(boss), cells(unit)) <= rules.boss().aggroRange())
                .min(java.util.Comparator.comparingInt((Unit unit) -> distance(cells(boss), cells(unit))).thenComparing(Unit::id))
                .orElse(null);
    }

    private int chebyshev(List<Position> first, List<Position> second) {
        return first.stream()
                .flatMapToInt(left -> second.stream()
                        .mapToInt(right -> Math.max(Math.abs(left.x() - right.x()), Math.abs(left.y() - right.y()))))
                .min()
                .orElse(Integer.MAX_VALUE);
    }

    private MatchState withUnits(MatchState state, Impact impact) {
        return new MatchState(
                state.matchId(), state.setupId(), state.rulesVersion(), impact.status, impact.winnerTeamId,
                state.revision(), state.eventSequence(), state.simulationTick(), state.mapWidth(), state.mapHeight(),
                state.teams(), impact.units, impact.retiredUnitIds, impact.headquarters, state.resourceNodes(),
                impact.buildings, state.projectiles(), state.processedCommandIds(), state.terrain()
        );
    }

    boolean hasSimulationWork(MatchState state, RuleSet rules) {
        return !state.projectiles().isEmpty() || state.buildings().stream()
                .filter(building -> building.hp() > 0 && building.type() == BuildingType.TOWER && !building.constructing())
                .anyMatch(tower -> closestTowerTarget(state, tower, rules.tower().range()) != null)
                || state.units().stream()
                .filter(unit -> unit.hp() > 0 && UnitType.BOSS.name().equals(unit.type()))
                .anyMatch(boss -> bossTarget(state, state.units(), boss, rules) != null
                        || boss.home() != null && !boss.home().equals(boss.position()));
    }

    private boolean enemyHeadquartersAt(
            MatchState state, List<Headquarters> headquarters, Position cell, Projectile projectile
    ) {
        Headquarters found = findHeadquartersAt(headquarters, cell);
        return found != null && !sameFaction(state, projectile.teamId(), found.teamId());
    }

    private boolean enemyUnitAt(MatchState state, List<Unit> units, Position cell, Projectile projectile) {
        Unit found = findUnitAt(units, cell);
        return found != null && !sameFaction(state, projectile.teamId(), found.teamId());
    }

    private List<Projectile> towerProjectiles(MatchState state, TickCommand command, RuleSet rules) {
        List<Projectile> projectiles = new ArrayList<>();
        if (state.simulationTick() % rules.tower().cooldownTicks() != 0) {
            return projectiles;
        }
        for (Building tower : state.buildings()) {
            if (tower.hp() == 0 || tower.type() != BuildingType.TOWER || tower.constructing()) {
                continue;
            }
            AttackTarget target = closestTowerTarget(state, tower, rules.tower().range());
            if (target == null) {
                continue;
            }
            Position targetCell = closestCell(target.cells(), tower.position());
            projectiles.add(new Projectile(
                    "projectile:tower:" + tower.id() + ":" + command.commandId(),
                    tower.teamId(), tower.id(), target.id(), tower.position(), targetCell, rules.tower().damage()
            ));
        }
        return projectiles;
    }

    private AttackTarget closestTowerTarget(MatchState state, Building tower, int range) {
        List<AttackTarget> targets = new ArrayList<>();
        state.units().stream()
                .filter(unit -> unit.hp() > 0 && !sameFaction(state, tower.teamId(), unit.teamId()))
                .forEach(unit -> targets.add(new AttackTarget(
                        unit.id(), unit.teamId(), cells(unit), distance(List.of(tower.position()), cells(unit))
                )));
        state.headquarters().stream()
                .filter(hq -> hq.hp() > 0 && !sameFaction(state, tower.teamId(), hq.teamId()))
                .forEach(hq -> targets.add(new AttackTarget(
                        hq.id(), hq.teamId(), List.of(hq.position()),
                        tower.position().manhattanDistance(hq.position())
                )));
        state.buildings().stream()
                .filter(building -> building.hp() > 0 && !building.id().equals(tower.id()))
                .filter(building -> building.type() != BuildingType.BRIDGE && building.type() != BuildingType.MINE
                        && building.type() != BuildingType.ROCK && building.type() != BuildingType.TORCH)
                .filter(building -> !sameFaction(state, tower.teamId(), building.teamId()))
                .forEach(building -> targets.add(new AttackTarget(
                        building.id(), building.teamId(), List.of(building.position()),
                        tower.position().manhattanDistance(building.position())
                )));
        return targets.stream()
                .filter(target -> target.distance() <= range)
                .min(java.util.Comparator.comparingInt(AttackTarget::distance).thenComparing(AttackTarget::id))
                .orElse(null);
    }

    private ApplyResult accept(
            MatchState previous,
            List<Unit> units,
            List<String> retiredUnitIds,
            List<Headquarters> headquarters,
            MatchStatus status,
            List<ResourceNode> resourceNodes,
            List<Building> buildings,
            List<Team> teams,
            List<Projectile> projectiles,
            String winnerTeamId,
            ActionCommand command,
            String targetId
    ) {
        long revision = previous.revision() + 1;
        long sequence = previous.eventSequence() + 1;
        List<String> processedCommandIds = previous.processedCommandIds();
        if (!(command instanceof TickCommand)) {
            List<String> recent = new ArrayList<>(processedCommandIds);
            recent.add(command.commandId());
            processedCommandIds = recent.size() > RECENT_COMMAND_ID_LIMIT
                    ? recent.subList(recent.size() - RECENT_COMMAND_ID_LIMIT, recent.size())
                    : recent;
        }
        MatchState next = new MatchState(
                previous.matchId(), previous.setupId(), previous.rulesVersion(), status, winnerTeamId,
                revision, sequence, previous.simulationTick() + (command instanceof TickCommand ? 1 : 0),
                previous.mapWidth(), previous.mapHeight(), teams, units, retiredUnitIds,
                headquarters, resourceNodes, buildings, projectiles, processedCommandIds, previous.terrain()
        );
        GameEvent event = new GameEvent(
                sequence, revision, command.commandId(), actionName(command), command.actorTeamId(),
                command.unitId(), targetId
        );
        return ApplyResult.success(next, List.of(event));
    }

    private String actionName(ActionCommand command) {
        if (command instanceof MoveCommand) return "MOVE";
        if (command instanceof WaitCommand) return "WAIT";
        if (command instanceof AttackCommand) return "ATTACK";
        if (command instanceof SpawnCommand) return "SPAWN";
        if (command instanceof HarvestCommand) return "HARVEST";
        if (command instanceof TickCommand) return "TICK";
        if (command instanceof CompleteCommand) return "COMPLETE";
        return "BUILD";
    }

    private boolean withinBounds(MatchState state, List<Position> positions) {
        return positions.stream().allMatch(position -> position.x() >= 0 && position.x() < state.mapWidth()
                && position.y() >= 0 && position.y() < state.mapHeight());
    }

    private boolean isOccupied(MatchState state, List<Position> positions, String ignoredUnitId) {
        return state.units().stream()
                .filter(unit -> unit.hp() > 0 && !unit.id().equals(ignoredUnitId))
                .flatMap(unit -> cells(unit).stream())
                .anyMatch(positions::contains)
                || state.headquarters().stream()
                .filter(headquarters -> headquarters.hp() > 0)
                .map(Headquarters::position)
                .anyMatch(positions::contains)
                || state.buildings().stream()
                .filter(building -> building.hp() > 0 && building.type() != BuildingType.BRIDGE
                        && building.type() != BuildingType.MINE && building.type() != BuildingType.TORCH)
                .map(Building::position)
                .anyMatch(positions::contains);
    }

    /** Torches of other factions under the given cells go out as a unit of teamId steps there. */
    private List<Building> putOutTorches(MatchState state, List<Building> buildings, List<Position> cells, String teamId) {
        List<Building> kept = buildings.stream()
                .filter(building -> building.type() != BuildingType.TORCH || building.hp() <= 0
                        || !cells.contains(building.position()) || sameFaction(state, teamId, building.teamId()))
                .toList();
        return kept.size() == buildings.size() ? buildings : kept;
    }

    /** Nothing is built on a mine that still holds something; a spent mine is plain ground. */
    private boolean onResource(MatchState state, List<Position> positions) {
        return state.resourceNodes().stream()
                .anyMatch(node -> node.amount() > 0 && positions.contains(node.position()));
    }

    /** Ground, or river covered by a standing bridge; blocked cells never. */
    private boolean walkable(MatchState state, List<Position> positions) {
        return positions.stream().allMatch(position -> switch (Terrain.at(state.terrain(), position)) {
            case Terrain.GROUND -> true;
            case Terrain.RIVER -> buildingAt(state.buildings(), position, BuildingType.BRIDGE) != null;
            default -> false;
        });
    }

    private Building buildingAt(List<Building> buildings, Position position, BuildingType type) {
        return buildings.stream()
                .filter(building -> building.hp() > 0 && building.type() == type && building.position().equals(position))
                .filter(building -> !building.constructing())
                .findFirst()
                .orElse(null);
    }

    /** Damage spread over several objects at once: a mine explosion or units drowning under a fallen bridge. */
    private final class Impact {
        private final MatchState state;
        private List<Unit> units;
        private List<String> retiredUnitIds;
        private List<Building> buildings;
        private List<Headquarters> headquarters;
        private MatchStatus status;
        private String winnerTeamId;

        private Impact(
                MatchState state, List<Unit> units, List<String> retiredUnitIds, List<Building> buildings,
                List<Headquarters> headquarters
        ) {
            this.state = state;
            this.units = units;
            this.retiredUnitIds = retiredUnitIds;
            this.buildings = buildings;
            this.headquarters = headquarters;
            this.status = state.status();
            this.winnerTeamId = state.winnerTeamId();
        }

        /**
         * Removes the mine and damages every unit, building and headquarters touching its 3x3 area; foot soldiers
         * (workers, swordsmen and archers) in it die outright.
         */
        private void explode(Building mine, int damage) {
            buildings = removeBuilding(buildings, mine.id());
            List<Position> area = cells(new Position(mine.position().x() - 1, mine.position().y() - 1), 3, 3);
            for (Unit unit : units) {
                if (unit.hp() > 0 && cells(unit).stream().anyMatch(area::contains)) {
                    damageUnit(unit.id(), onFoot(unit) ? unit.hp() : damage);
                }
            }
            for (Building building : buildings) {
                if (building.hp() > 0 && area.contains(building.position()) && building.type() != BuildingType.BRIDGE
                        && building.type() != BuildingType.MINE && building.type() != BuildingType.ROCK) {
                    Building damaged = building.takeDamage(damage);
                    buildings = damaged.hp() == 0
                            ? removeBuilding(buildings, damaged.id())
                            : replaceBuilding(buildings, damaged);
                }
            }
            for (Headquarters item : headquarters) {
                if (item.hp() > 0 && area.contains(item.position())) {
                    damageHeadquarters(item, damage);
                }
            }
        }

        private void damageHeadquarters(Headquarters item, int damage) {
            Headquarters damaged = item.takeDamage(damage);
            headquarters = replaceHeadquarters(headquarters, damaged);
            if (damaged.hp() == 0 && status != MatchStatus.FINISHED
                    && hasSingleActiveFaction(state.teams(), headquarters)) {
                status = MatchStatus.FINISHED;
                winnerTeamId = firstActiveTeamId(headquarters);
            }
        }

        /** A bolt lands: every enemy touching the block is hurt once; bridges and rocks only when aimed at. */
        private void splash(Projectile bolt, List<Position> block) {
            for (Unit unit : units) {
                if (unit.hp() > 0 && !sameFaction(state, bolt.teamId(), unit.teamId())
                        && cells(unit).stream().anyMatch(block::contains)) {
                    damageUnit(unit.id(), bolt.damage());
                }
            }
            for (Building building : buildings) {
                boolean aimed = building.id().equals(bolt.targetId());
                boolean hurt = building.hp() > 0 && block.contains(building.position()) && switch (building.type()) {
                    case MINE -> false;
                    case BRIDGE, ROCK -> aimed;
                    default -> !sameFaction(state, bolt.teamId(), building.teamId());
                };
                if (hurt) {
                    Building damaged = building.takeDamage(bolt.buildingDamage());
                    buildings = damaged.hp() == 0
                            ? removeBuilding(buildings, damaged.id())
                            : replaceBuilding(buildings, damaged);
                    if (damaged.hp() == 0 && damaged.type() == BuildingType.BRIDGE) {
                        drownAt(damaged.position());
                    }
                }
            }
            for (Headquarters item : headquarters) {
                if (item.hp() > 0 && block.contains(item.position()) && !sameFaction(state, bolt.teamId(), item.teamId())) {
                    damageHeadquarters(item, bolt.buildingDamage());
                }
            }
        }

        private void drownAt(Position cell) {
            for (Unit unit : units) {
                if (unit.hp() > 0 && cells(unit).contains(cell)) {
                    damageUnit(unit.id(), unit.hp());
                }
            }
        }

        private void damageUnit(String unitId, int damage) {
            Unit current = findUnit(units, unitId);
            if (current == null) {
                return;
            }
            Unit damaged = current.takeDamage(damage);
            if (damaged.hp() == 0) {
                units = removeUnit(units, unitId);
                retiredUnitIds = new ArrayList<>(retiredUnitIds);
                retiredUnitIds.add(unitId);
            } else {
                units = replaceUnit(units, damaged);
            }
        }
    }

    private Unit findUnit(MatchState state, String unitId) {
        return findUnit(state.units(), unitId);
    }

    private Unit findUnit(List<Unit> units, String unitId) {
        return units.stream().filter(unit -> unit.id().equals(unitId)).findFirst().orElse(null);
    }

    private Headquarters findHeadquarters(MatchState state, String headquartersId) {
        return findHeadquarters(state.headquarters(), headquartersId);
    }

    private Headquarters findHeadquarters(List<Headquarters> headquarters, String headquartersId) {
        return headquarters.stream()
                .filter(item -> item.id().equals(headquartersId))
                .findFirst().orElse(null);
    }

    private List<Position> cells(Unit unit) {
        return cells(unit.position(), unit.width(), unit.height());
    }

    private List<Position> cells(Position anchor, int width, int height) {
        List<Position> cells = new ArrayList<>(width * height);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                cells.add(new Position(anchor.x() + x, anchor.y() + y));
            }
        }
        return cells;
    }

    private int distance(List<Position> first, List<Position> second) {
        return first.stream()
                .flatMapToInt(left -> second.stream().mapToInt(left::manhattanDistance))
                .min()
                .orElseThrow();
    }

    private Position closestCell(List<Position> candidates, Position origin) {
        return candidates.stream()
                .min(java.util.Comparator
                        .comparingInt(origin::manhattanDistance)
                        .thenComparingInt(Position::y)
                        .thenComparingInt(Position::x))
                .orElseThrow();
    }

    private Position adjacentPosition(
            Position source,
            int sourceWidth,
            int sourceHeight,
            int targetWidth,
            int targetHeight,
            Direction direction
    ) {
        return switch (direction) {
            case RIGHT -> new Position(source.x() + sourceWidth, source.y());
            case LEFT -> new Position(source.x() - targetWidth, source.y());
            case DOWN -> new Position(source.x(), source.y() + sourceHeight);
            case UP -> new Position(source.x(), source.y() - targetHeight);
        };
    }

    private boolean entityIdExists(MatchState state, String entityId) {
        return findUnit(state, entityId) != null || findHeadquarters(state, entityId) != null
                || state.resourceNodes().stream().anyMatch(node -> node.id().equals(entityId))
                || state.buildings().stream().anyMatch(building -> building.id().equals(entityId));
    }

    private Team findTeam(MatchState state, String teamId) {
        return state.teams().stream().filter(team -> team.id().equals(teamId)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown team: " + teamId));
    }

    private boolean sameFaction(MatchState state, String firstTeamId, String secondTeamId) {
        return findTeam(state, firstTeamId).factionId().equals(findTeam(state, secondTeamId).factionId());
    }

    private boolean hasSingleActiveFaction(List<Team> teams, List<Headquarters> headquarters) {
        return headquarters.stream()
                .filter(headquartersItem -> headquartersItem.hp() > 0)
                .map(headquartersItem -> teams.stream()
                        .filter(team -> team.id().equals(headquartersItem.teamId()))
                        .findFirst()
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Unknown team: " + headquartersItem.teamId()
                        ))
                        .factionId())
                .distinct()
                .limit(2)
                .count() == 1;
    }

    private String firstActiveTeamId(List<Headquarters> headquarters) {
        return headquarters.stream()
                .filter(item -> item.hp() > 0)
                .map(Headquarters::teamId)
                .findFirst()
                .orElse(null);
    }

    private ProductionSource productionSource(MatchState state, SpawnCommand command) {
        if (command.sourceId() == null || command.sourceId().isBlank()) {
            return null;
        }
        Headquarters headquarters = findHeadquarters(state, command.sourceId());
        if (headquarters != null && headquarters.hp() > 0) {
            return new ProductionSource(
                    headquarters.id(), headquarters.teamId(), headquarters.position(), null
            );
        }
        Building building = state.buildings().stream()
                .filter(item -> item.id().equals(command.sourceId()) && item.hp() > 0 && !item.constructing())
                .findFirst()
                .orElse(null);
        return building == null ? null : new ProductionSource(
                building.id(), building.teamId(), building.position(), building.type()
        );
    }

    private List<Unit> replaceUnit(List<Unit> units, Unit replacement) {
        return units.stream().map(unit -> unit.id().equals(replacement.id()) ? replacement : unit).toList();
    }

    private List<Unit> removeUnit(List<Unit> units, String unitId) {
        return units.stream().filter(unit -> !unit.id().equals(unitId)).toList();
    }

    private List<Headquarters> replaceHeadquarters(List<Headquarters> headquarters, Headquarters replacement) {
        return headquarters.stream().map(item -> item.id().equals(replacement.id()) ? replacement : item).toList();
    }

    private List<ResourceNode> replaceResource(List<ResourceNode> resources, ResourceNode replacement) {
        return resources.stream().map(resource -> resource.id().equals(replacement.id()) ? replacement : resource).toList();
    }

    private List<Team> replaceTeam(List<Team> teams, Team replacement) {
        return teams.stream().map(team -> team.id().equals(replacement.id()) ? replacement : team).toList();
    }

    /**
     * unit: the target is a unit; explicitOnly: a bridge or rock, which a plain hit() skips;
     * rock: only workers and siege engines may aim at it.
     */
    private record AttackTarget(
            String id, String teamId, List<Position> cells, int distance, boolean unit, boolean explicitOnly,
            boolean rock
    ) {
        AttackTarget(String id, String teamId, List<Position> cells, int distance) {
            this(id, teamId, cells, distance, false, false, false);
        }

        AttackTarget(String id, String teamId, List<Position> cells, int distance, boolean unit, boolean explicitOnly) {
            this(id, teamId, cells, distance, unit, explicitOnly, false);
        }
    }

    private Building findBuildingAt(List<Building> buildings, Position position) {
        return buildings.stream()
                .filter(building -> building.hp() > 0 && building.position().equals(position))
                .findFirst()
                .orElse(null);
    }

    private Headquarters findHeadquartersAt(List<Headquarters> headquarters, Position position) {
        return headquarters.stream()
                .filter(item -> item.hp() > 0 && item.position().equals(position))
                .findFirst()
                .orElse(null);
    }

    private Unit findUnitAt(List<Unit> units, Position position) {
        return units.stream()
                .filter(unit -> unit.hp() > 0 && cells(unit).contains(position))
                .findFirst()
                .orElse(null);
    }

    private List<Building> replaceBuilding(List<Building> buildings, Building replacement) {
        return buildings.stream()
                .map(building -> building.id().equals(replacement.id()) ? replacement : building)
                .toList();
    }

    private List<Building> removeBuilding(List<Building> buildings, String buildingId) {
        return buildings.stream().filter(building -> !building.id().equals(buildingId)).toList();
    }

    private record ProductionSource(String id, String teamId, Position position, BuildingType buildingType) {
        boolean supports(UnitType unitType) {
            return buildingType == null
                    ? unitType == UnitType.WORKER
                    : buildingType == BuildingType.BARRACKS && unitType != UnitType.WORKER && unitType != UnitType.BOSS;
        }
    }
}
