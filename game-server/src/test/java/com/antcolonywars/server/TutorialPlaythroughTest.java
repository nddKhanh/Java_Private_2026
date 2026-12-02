package com.antcolonywars.server;

import com.antcolonywars.core.ActionCommand;
import com.antcolonywars.core.BuildCommand;
import com.antcolonywars.core.BuildingType;
import com.antcolonywars.core.Direction;
import com.antcolonywars.core.HarvestCommand;
import com.antcolonywars.core.MatchState;
import com.antcolonywars.core.MoveCommand;
import com.antcolonywars.core.Position;
import com.antcolonywars.core.SpawnCommand;
import com.antcolonywars.core.Unit;
import com.antcolonywars.core.WaitCommand;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A computer player goes through every step, so the level can be finished with its rules and map. */
class TutorialPlaythroughTest {
    private static final String PLAYER = TutorialScenario.PLAYER_TEAM;
    private static final Position WOOD = new Position(9, 17);
    private static final Position MEAT = new Position(12, 24);

    private MatchCoordinator coordinator;
    private TutorialDirector director;
    private int nextId;
    private final List<String> visited = new ArrayList<>();
    /** Fighters seen alive during the enemy wave, to count how many it killed. */
    private final Set<String> waveFighters = new java.util.HashSet<>();
    private int waveLosses = -1;

    @Test
    void aComputerPlayerFinishesEveryStep() throws IOException {
        ObjectMapper objectMapper = new ObjectMapper();
        TutorialScenario scenario = TutorialScenario.load(objectMapper);
        coordinator = new MatchCoordinator(scenario.setup("tutorial-play", scenario.ruleSet(
                objectMapper, serverRules(), 250)));
        director = new TutorialDirector(scenario, coordinator, "token");

        int stops = 0;
        for (int tick = 0; tick < 20_000 && !director.view().finished(); tick++) {
            TutorialDirector.View view = director.view();
            if (!visited.contains(view.id())) {
                visited.add(view.id());
                if (!view.id().equals("enemy-wave") && !waveFighters.isEmpty() && waveLosses < 0) {
                    Set<String> alive = new java.util.HashSet<>(fighters().stream().map(Unit::id).toList());
                    waveLosses = (int) waveFighters.stream().filter(id -> !alive.contains(id)).count();
                }
            }
            if (view.waiting()) {
                assertTrue(++stops < 60, "stopped too often at " + view.id() + ": " + view.hint() + " | " + describe());
                if (coordinator.state().status() == com.antcolonywars.core.MatchStatus.FINISHED
                        && !TutorialScenario.PLAYER_TEAM.equals(coordinator.state().winnerTeamId())) {
                    director.onRetry();
                } else if ("continue".equals(view.mode())) {
                    director.onContinue();
                } else {
                    start(view.id());
                }
                continue;
            }
            if (view.id().equals("enemy-wave")) {
                fighters().forEach(unit -> waveFighters.add(unit.id()));
            }
            steer(view.id());
            director.afterTick(coordinator.advanceTick());
        }

        assertTrue(director.view().finished(), "stuck at " + director.view().id() + ": " + director.view().hint());
        // The hunt only shows when the wave left raiders in the dark.
        assertEquals(scenario.steps().stream().map(TutorialScenario.Step::id)
                .filter(id -> !id.equals("hunt") || visited.contains("hunt")).toList(), visited);
        assertEquals(PLAYER, coordinator.state().winnerTeamId());
        assertTrue(waveLosses <= 2, "the wave killed " + waveLosses + " fighters, more than its limit");
    }

    /** The commands a player sends when a step waits for code. */
    private void start(String step) {
        List<ActionCommand> commands = new ArrayList<>();
        switch (step) {
            case "spawn-worker" -> commands.add(spawn("hq", "w1", "WORKER", Direction.RIGHT));
            case "build-without-wood", "build-barracks" ->
                    commands.add(new BuildCommand(id(), PLAYER, "w1", "bk1", BuildingType.BARRACKS, Direction.DOWN));
            case "spawn-without-meat" -> commands.add(spawn("bk1", "m1", "MELEE", Direction.RIGHT));
            case "spawn-melee" -> {
                commands.add(spawn("bk1", "m1", "MELEE", Direction.RIGHT));
                commands.add(spawn("bk1", "m2", "MELEE", Direction.LEFT));
            }
            default -> {
                if (unit("w1") != null) {
                    commands.add(new WaitCommand(id(), PLAYER, "w1"));
                }
            }
        }
        coordinator.enqueue(PLAYER, "batch-" + id(), commands);
        director.onBatch();
    }

    /** What the player keeps doing while a step runs: one command for each bot that is idle. */
    private void steer(String step) {
        List<ActionCommand> commands = new ArrayList<>();
        Unit worker = unit("w1");
        switch (step) {
            case "harvest-wood" -> gather(worker, WOOD, commands);
            case "harvest-meat" -> gather(worker, MEAT, commands);
            case "torch" -> {
                Position spot = new Position(11, 15);
                boolean lit = coordinator.state().buildings().stream().anyMatch(building -> building.id().equals("t1"));
                if (worker != null && !lit && idle(worker.id())) {
                    if (worker.position().equals(spot)) {
                        commands.add(new BuildCommand(id(), PLAYER, "w1", "t1", BuildingType.TORCH, Direction.LEFT));
                    } else {
                        walk(worker, Set.of(spot), commands);
                    }
                }
            }
            case "break-rock" -> {
                Position spot = new Position(11, 14);
                if (worker != null && idle(worker.id())) {
                    if (worker.position().equals(spot)) {
                        commands.add(new com.antcolonywars.core.AttackCommand(id(), PLAYER, "w1", Direction.UP));
                    } else {
                        walk(worker, Set.of(spot), commands);
                    }
                }
            }
            case "fight-boss" -> fighters().forEach(unit -> attack(unit, cellsOf("boss-1"), false, commands));
            case "more-troops" -> {
                if (fighters().size() + 1 < 6) {
                    spawnFrom(Direction.values()[nextId % 4], "f" + nextId, nextId % 2 == 0 ? "MELEE" : "RANGED", commands);
                }
                fighters().forEach(unit -> stepAside(unit, commands));
            }
            case "enemy-wave" -> {
                if (fighters().size() < 7) {
                    spawnFrom(Direction.values()[nextId % 4], "g" + nextId, "RANGED", commands);
                }
                fighters().forEach(unit -> attack(unit, cellsOf("raider-1", "raider-2", "raider-3"), false, commands));
            }
            case "hunt" -> fighters().forEach(unit -> attack(unit, cellsOf("raider-1", "raider-2", "raider-3"), false, commands));
            case "build-siege" -> {
                spawnFrom(Direction.values()[nextId % 4], "s1", "SIEGE", commands);
                fighters().forEach(unit -> stepAside(unit, commands));
            }
            case "tower" -> siege().forEach(unit -> attack(unit, cellsOf("enemy-tower"), false, commands));
            case "gather" -> {
                List<String> squad = List.of("m9", "m10", "m11");
                squad.stream().filter(unitId -> unit(unitId) == null).findFirst()
                        .ifPresent(unitId -> spawnFrom(Direction.RIGHT, unitId, "MELEE", commands));
                for (int k = 0; k < squad.size(); k++) {
                    Unit member = unit(squad.get(k));
                    if (member != null) {
                        walk(member, Set.of(new Position(30, 21 - k)), commands);
                    }
                }
            }
            case "charge" -> List.of("m9", "m10", "m11").stream().map(this::unit)
                    .filter(member -> member != null && idle(member.id()))
                    .forEach(member -> commands.add(new MoveCommand(id(), PLAYER, member.id(), Direction.RIGHT)));
            case "destroy-hq" -> siege().forEach(unit -> attack(unit, cellsOf("enemy-hq"), false, commands));
            default -> {
            }
        }
        if (!commands.isEmpty()) {
            coordinator.enqueue(PLAYER, "batch-" + id(), commands);
        }
    }

    private void gather(Unit worker, Position node, List<ActionCommand> commands) {
        if (worker == null || !idle(worker.id())) {
            return;
        }
        if (worker.position().equals(node)) {
            commands.add(new HarvestCommand(id(), PLAYER, worker.id()));
        } else {
            add(commands, TutorialMoves.next(coordinator.state(), worker, PLAYER, Set.of(node), 0, true, false, id()));
        }
    }

    private void attack(Unit unit, Set<Position> targets, boolean overMines, List<ActionCommand> commands) {
        if (!idle(unit.id())) {
            return;
        }
        int range = coordinator.rules().unit(unit.type()).range();
        add(commands, TutorialMoves.next(coordinator.state(), unit, PLAYER, targets, range, true, overMines, id()));
    }

    private void walk(Unit unit, Set<Position> goal, List<ActionCommand> commands) {
        if (idle(unit.id()) && !goal.contains(unit.position())) {
            add(commands, TutorialMoves.next(coordinator.state(), unit, PLAYER, goal, 0, true, true, id()));
        }
    }

    /** Moves a fighter standing next to the barracks out of the way of the next unit. */
    private void stepAside(Unit unit, List<ActionCommand> commands) {
        Position barracks = coordinator.state().buildings().stream()
                .filter(building -> building.id().equals("bk1")).findFirst().orElseThrow().position();
        if (idle(unit.id()) && TutorialMoves.distance(TutorialMoves.cells(unit.position(), unit.width()),
                Set.of(barracks)) <= 2) {
            add(commands, TutorialMoves.next(coordinator.state(), unit, PLAYER, Set.of(new Position(14, 12)), 0,
                    true, false, id()));
        }
    }

    private void spawnFrom(Direction direction, String unitId, String type, List<ActionCommand> commands) {
        if (idle("bk1") && unit(unitId) == null) {
            commands.add(spawn("bk1", unitId, type, direction));
        }
    }

    private SpawnCommand spawn(String source, String unitId, String type, Direction direction) {
        return new SpawnCommand(id(), PLAYER, source, unitId, unitId, type, direction);
    }

    private void add(List<ActionCommand> commands, ActionCommand command) {
        if (command != null) {
            commands.add(command);
        }
    }

    private List<Unit> fighters() {
        return coordinator.state().units().stream()
                .filter(unit -> unit.hp() > 0 && unit.teamId().equals(PLAYER) && !unit.type().equals("WORKER"))
                .toList();
    }

    private List<Unit> siege() {
        return fighters().stream().filter(unit -> unit.type().equals("SIEGE")).toList();
    }

    private Set<Position> cellsOf(String... ids) {
        MatchState state = coordinator.state();
        Set<Position> cells = new LinkedHashSet<>();
        for (String id : ids) {
            state.units().stream().filter(unit -> unit.id().equals(id) && unit.hp() > 0)
                    .forEach(unit -> cells.addAll(TutorialMoves.cells(unit.position(), unit.width())));
            state.buildings().stream().filter(building -> building.id().equals(id) && building.hp() > 0)
                    .forEach(building -> cells.add(building.position()));
            state.headquarters().stream().filter(hq -> hq.id().equals(id) && hq.hp() > 0)
                    .forEach(hq -> cells.add(hq.position()));
        }
        return cells;
    }

    private Unit unit(String id) {
        return coordinator.state().units().stream()
                .filter(unit -> unit.id().equals(id) && unit.hp() > 0).findFirst().orElse(null);
    }

    private boolean idle(String subject) {
        return coordinator.idle(PLAYER, List.of(subject));
    }

    private String describe() {
        MatchState state = coordinator.state();
        return "status=" + state.status() + " winner=" + state.winnerTeamId() + " tick=" + state.simulationTick()
                + " hq=" + state.headquarters().stream().map(hq -> hq.id() + ":" + hq.hp()).toList()
                + " units=" + state.units().stream().filter(unit -> unit.hp() > 0)
                .map(unit -> unit.id() + "@" + unit.position().x() + "," + unit.position().y() + ":" + unit.hp()).toList();
    }

    private String id() {
        return "p" + (++nextId);
    }

    private static GameProfileProperties.Rules serverRules() throws IOException {
        var sources = new YamlPropertySourceLoader().load("rules", new ClassPathResource("game-rules.yml"));
        return new Binder(ConfigurationPropertySources.from(sources))
                .bind("game.profile.rules", GameProfileProperties.Rules.class)
                .get();
    }
}
