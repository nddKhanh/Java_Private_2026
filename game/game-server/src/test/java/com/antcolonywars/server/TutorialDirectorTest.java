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
import com.antcolonywars.core.Terrain;
import com.antcolonywars.core.Unit;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TutorialDirectorTest {
    private static final String PLAYER = TutorialScenario.PLAYER_TEAM;

    private TutorialScenario scenario;
    private MatchCoordinator coordinator;
    private TutorialDirector director;
    private int nextId;

    @BeforeEach
    void setUp() throws IOException {
        ObjectMapper objectMapper = new ObjectMapper();
        scenario = TutorialScenario.load(objectMapper);
        coordinator = new MatchCoordinator(scenario.setup("tutorial-test", scenario.ruleSet(
                objectMapper, serverRules(), 250)));
        director = new TutorialDirector(scenario, coordinator, "token");
    }

    @Test
    void hiddenCellsAreTheClosedGroundBesideTheOpenArea() {
        TutorialScenario.Area view = director.view().view();
        List<TutorialScenario.Cell> hidden = director.view().hiddenCells();

        assertFalse(hidden.isEmpty());
        for (TutorialScenario.Cell cell : hidden) {
            assertFalse(view.contains(cell.x(), cell.y()));
            assertTrue(view.contains(cell.x() - 1, cell.y()) || view.contains(cell.x() + 1, cell.y())
                    || view.contains(cell.x(), cell.y() - 1) || view.contains(cell.x(), cell.y() + 1));
            assertTrue(scenario.terrain().get(cell.y()).charAt(cell.x()) != Terrain.BLOCKED);
        }
        // Real rock beside the open area keeps its wall, so it is never hidden.
        for (int y = view.y(); y < view.y() + view.h(); y++) {
            for (int x : new int[] {view.x() - 1, view.x() + view.w()}) {
                if (x >= 0 && x < scenario.size() && scenario.terrain().get(y).charAt(x) == Terrain.BLOCKED) {
                    assertFalse(hidden.contains(new TutorialScenario.Cell(x, y)));
                }
            }
        }
    }

    @Test
    void theSetupStepWaitsForContinueAndIgnoresCode() {
        assertEquals("setup", director.view().id());
        assertFalse(director.onBatch());
        assertTrue(director.onContinue());
        assertEquals(2, director.view().step());
        assertTrue(director.view().waiting());
    }

    @Test
    void startsPausedWithTheHeadquartersAloneAndTheRestOfTheMapClosed() {
        MatchState state = coordinator.state();

        assertTrue(coordinator.paused());
        assertTrue(director.view().waiting());
        assertEquals(1, director.view().step());
        assertEquals(List.of("desktop"), director.view().checks());
        assertTrue(state.units().stream().noneMatch(unit -> unit.teamId().equals(PLAYER)));
        assertEquals(Terrain.GROUND, Terrain.at(state.terrain(), new Position(6, 20)));
        assertEquals(Terrain.BLOCKED, Terrain.at(state.terrain(), new Position(9, 17)));
        assertTrue(director.closedIds(state).containsAll(List.of("wood-1", "enemy-hq")));
        assertFalse(director.closedIds(state).contains("hq"));
    }

    @Test
    void reachesTheGoalsByWhatHappensEvenOnARoundaboutPath() {
        director.onContinue();
        send(new SpawnCommand(id(), PLAYER, "hq", "w1", "w1", "WORKER", Direction.RIGHT));
        runUntilWaiting();
        assertEquals(3, director.view().step());

        send(new BuildCommand(id(), PLAYER, "w1", "bk1", BuildingType.BARRACKS, Direction.DOWN));
        runUntilWaiting();
        assertEquals(4, director.view().step());
        assertEquals(Terrain.GROUND, Terrain.at(coordinator.state().terrain(), new Position(9, 17)));

        // Down and back up before heading for the wood: a longer walk still counts.
        List<ActionCommand> walk = new ArrayList<>();
        walk.add(move(Direction.DOWN));
        walk.add(move(Direction.UP));
        for (int step = 0; step < 3; step++) {
            walk.add(move(Direction.UP));
        }
        for (int step = 0; step < 3; step++) {
            walk.add(move(Direction.RIGHT));
        }
        for (int harvest = 0; harvest < 6; harvest++) {
            walk.add(new HarvestCommand(id(), PLAYER, "w1"));
        }
        send(walk.toArray(ActionCommand[]::new));
        runUntilWaiting();

        assertEquals("build-barracks", director.view().id());
        assertTrue(coordinator.paused());
    }

    @Test
    void stopsWithTheHintWhenEverythingIsIdleShortOfTheGoal() {
        director.onContinue();
        send(new SpawnCommand(id(), PLAYER, "hq", "w1", "w1", "WORKER", Direction.RIGHT));
        runUntilWaiting();
        send(move(Direction.UP));
        runUntilWaiting();

        assertEquals(3, director.view().step());
        assertNotNull(director.view().hint());
        assertTrue(coordinator.paused());
    }

    @Test
    void retryGoesBackToTheStartOfTheStep() {
        director.onContinue();
        send(new SpawnCommand(id(), PLAYER, "hq", "w1", "w1", "WORKER", Direction.RIGHT));
        runUntilWaiting();
        Position start = worker().position();
        send(move(Direction.UP));
        runUntilWaiting();

        assertTrue(director.onRetry());

        assertEquals(start, worker().position());
        assertNull(director.view().hint());
        assertTrue(director.view().waiting());
    }

    @Test
    void closedCellsAreRockSoUnitsCannotLeaveTheOpenArea() {
        director.onContinue();
        send(new SpawnCommand(id(), PLAYER, "hq", "w1", "w1", "WORKER", Direction.RIGHT));
        runUntilWaiting();
        send(move(Direction.RIGHT), move(Direction.RIGHT), move(Direction.RIGHT));
        runUntilWaiting();

        assertEquals(new Position(7, 20), worker().position());
        assertFalse(coordinator.state().terrain().get(20).charAt(8) == Terrain.GROUND);
    }

    private void send(ActionCommand... commands) {
        coordinator.enqueue(PLAYER, "batch-" + id(), List.of(commands));
        director.onBatch();
    }

    private void runUntilWaiting() {
        for (int tick = 0; tick < 400 && !director.view().waiting() && !director.view().finished(); tick++) {
            director.afterTick(coordinator.advanceTick());
        }
        assertTrue(director.view().waiting() || director.view().finished(), "the tutorial never stopped");
    }

    private MoveCommand move(Direction direction) {
        return new MoveCommand(id(), PLAYER, "w1", direction);
    }

    private Unit worker() {
        return coordinator.state().units().stream().filter(unit -> unit.id().equals("w1")).findFirst().orElseThrow();
    }

    private String id() {
        return "c" + (++nextId);
    }

    private static GameProfileProperties.Rules serverRules() throws IOException {
        var sources = new YamlPropertySourceLoader().load("rules", new ClassPathResource("game-rules.yml"));
        return new Binder(ConfigurationPropertySources.from(sources))
                .bind("game.profile.rules", GameProfileProperties.Rules.class)
                .get();
    }
}
