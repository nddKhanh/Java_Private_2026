package com.antcolonywars.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class GameSession {
    private final RuleSet rules;
    private final GameEngine engine;
    private final List<ActionCommand> commandLog = new ArrayList<>();
    private MatchState state;

    public GameSession(MatchSetup setup) {
        this(setup, null);
    }

    public GameSession(MatchSetup setup, MatchState restoredState) {
        Objects.requireNonNull(setup, "setup");
        this.rules = setup.rules();
        this.engine = new GameEngine();
        MatchState initialState = MatchFactory.create(setup);
        if (restoredState != null) {
            validateRestoredState(initialState, restoredState);
        }
        this.state = restoredState == null ? initialState : restoredState;
    }

    public ApplyResult apply(GameCommand command) {
        ApplyResult result = engine.apply(state, command, rules);
        if (result.accepted() && command instanceof ActionCommand action) {
            state = result.state();
            commandLog.add(action);
        }
        return result;
    }

    /**
     * Runs one tick: the head of every queue whose bot is not busy, in queued order, then the constructions
     * that end now, then projectiles and towers. Each accepted command keeps its bot busy for the ticks its rules
     * give it.
     * A head whose subject does not exist yet waits while an earlier command of its batch is still queued
     * (for example a SPAWN from a barracks the same batch is building); any other failure drops the rest
     * of that batch for that subject. Once the match is finished every queue is emptied.
     */
    public QueueTickResult advanceTick(CommandQueue queue) {
        List<GameEvent> events = new ArrayList<>();
        List<CommandRejection> rejections = new ArrayList<>();
        // A mine leaves the board only by blowing up, so the mines gone after the tick are the ones that exploded.
        java.util.Map<String, Position> minesBefore = new java.util.HashMap<>();
        state.buildings().stream()
                .filter(building -> building.type() == BuildingType.MINE)
                .forEach(mine -> minesBefore.put(mine.id(), mine.position()));
        // Constructions lost with an in-memory queue, such as after a restart, start their timer again.
        for (Building building : state.buildings()) {
            if (building.constructing() && !queue.isConstructing(building.id())) {
                queue.startConstruction(building.id(), rules.building(building.type()).buildTicks());
            }
        }
        for (CommandQueue.Entry head : queue.heads()) {
            if (queue.isBusy(head.subjectId())) {
                continue;
            }
            ActionCommand running = head.command() instanceof AutoHarvestCommand auto
                    ? engine.nextHarvestStep(state, auto) : head.command();
            ApplyResult result = apply(running);
            if (result.accepted()) {
                // An automatic harvest stays queued while it only walks.
                if (!(head.command() instanceof AutoHarvestCommand) || running instanceof HarvestCommand) {
                    queue.pop(head);
                }
                events.addAll(result.events());
                occupy(queue, head, running, result);
                continue;
            }
            if (waitsForEarlierCommand(result.error()) && queue.hasEarlierPending(head)) {
                continue;
            }
            // A SPAWN from a building still under construction waits until it is finished.
            if (result.error() == ErrorCode.PRODUCTION_SOURCE_NOT_FOUND && queue.isConstructing(head.subjectId())) {
                continue;
            }
            int dropped = queue.dropBatch(head);
            rejections.add(new CommandRejection(
                    head.teamId(), head.batchId(), head.command().commandId(), head.subjectId(),
                    CommandRejection.actionOf(head.command()), result.error(), Math.max(0, dropped - 1)
            ));
        }
        for (String buildingId : queue.elapseTick()) {
            Building building = state.buildings().stream().filter(item -> item.id().equals(buildingId)).findFirst().orElse(null);
            if (building != null) {
                ApplyResult result = apply(new CompleteCommand("system:complete:" + buildingId, building.teamId(), buildingId));
                events.addAll(result.events());
            }
        }
        events.addAll(advanceTick().events());
        if (state.status() == MatchStatus.FINISHED) {
            queue.clearAll();
        }
        state.buildings().forEach(building -> minesBefore.remove(building.id()));
        return new QueueTickResult(state, events, rejections, List.copyOf(minesBefore.values()));
    }

    /**
     * Ticks an accepted command takes; the builder stays busy until the building it started is finished,
     * and an automatic attack that found nobody costs one tick.
     */
    private void occupy(
            CommandQueue queue, CommandQueue.Entry head, ActionCommand command, ApplyResult result
    ) {
        int ticks = switch (command) {
            case MoveCommand move -> unitStats(move.unitId()).moveTicks();
            case AttackCommand attack -> result.events().stream().anyMatch(event -> event.targetId() != null)
                    ? unitStats(attack.unitId()).attackTicks()
                    : 1;
            case HarvestCommand ignored -> rules.harvestTicks();
            case SpawnCommand spawn -> rules.unit(spawn.unitType()).trainTicks();
            case BuildCommand build -> {
                int buildTicks = rules.building(build.buildingType()).buildTicks();
                queue.startConstruction(build.buildingId(), buildTicks);
                yield buildTicks;
            }
            default -> 1;
        };
        // The tick that ran the command is counted off at its end, so the bot is free again after ticks.
        queue.occupy(head.subjectId(), ticks);
    }

    private RuleSet.UnitStats unitStats(String unitId) {
        return state.units().stream()
                .filter(unit -> unit.id().equals(unitId))
                .findFirst()
                .map(unit -> rules.unit(unit.type()))
                .orElse(rules.unit(UnitType.WORKER));
    }

    private static boolean waitsForEarlierCommand(ErrorCode error) {
        return error == ErrorCode.UNIT_NOT_FOUND || error == ErrorCode.PRODUCTION_SOURCE_NOT_FOUND;
    }

    public ApplyResult advanceTick() {
        if (!engine.hasSimulationWork(state, rules)) {
            return ApplyResult.success(state, List.of());
        }
        return apply(new TickCommand("system:tick:" + (state.simulationTick() + 1)));
    }

    public MatchState state() {
        return state;
    }

    public List<ActionCommand> commandLog() {
        return List.copyOf(commandLog);
    }

    private void validateRestoredState(MatchState initialState, MatchState restoredState) {
        if (!initialState.matchId().equals(restoredState.matchId())
                || !initialState.setupId().equals(restoredState.setupId())
                || !initialState.rulesVersion().equals(restoredState.rulesVersion())
                || initialState.mapWidth() != restoredState.mapWidth()
                || initialState.mapHeight() != restoredState.mapHeight()
                || !initialState.teams().stream().map(Team::id).toList()
                .equals(restoredState.teams().stream().map(Team::id).toList())) {
            throw new IllegalArgumentException("Restored state does not match the configured setup");
        }
    }
}
