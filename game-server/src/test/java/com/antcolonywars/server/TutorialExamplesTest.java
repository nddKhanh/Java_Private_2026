package com.antcolonywars.server;

import com.antcolonywars.core.ActionCommand;
import com.antcolonywars.core.AttackCommand;
import com.antcolonywars.core.BuildCommand;
import com.antcolonywars.core.BuildingType;
import com.antcolonywars.core.CommandRejection;
import com.antcolonywars.core.Direction;
import com.antcolonywars.core.ErrorCode;
import com.antcolonywars.core.AutoHarvestCommand;
import com.antcolonywars.core.MatchState;
import com.antcolonywars.core.MoveCommand;
import com.antcolonywars.core.Position;
import com.antcolonywars.core.QueueTickResult;
import com.antcolonywars.core.SpawnCommand;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;

import javax.tools.ToolProvider;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A player who copies each step's example code as it is finishes the level, and no command is refused by accident. */
class TutorialExamplesTest {
    private static final String PLAYER = TutorialScenario.PLAYER_TEAM;
    /** Calls the examples may use, compiled next to them so the example runs against a recording bot. */
    private static final String BOT_INTERFACE = """
            package example;
            public interface ExampleBot {
                void select(String id);
                void go(String direction);
                void hit();
                void hit(String direction);
                void hit(int x, int y);
                void mine();
                void build(String id, String type, String direction);
                void spawn(String id, String type, String direction);
            }
            """;

    @TempDir
    Path work;
    private int nextId;

    @Test
    void copyingEveryExampleFinishesTheLevel() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper();
        TutorialScenario scenario = TutorialScenario.load(objectMapper);
        Map<String, JsonNode> steps = new HashMap<>();
        try (InputStream input = new ClassPathResource("tutorial/tutorial.json").getInputStream()) {
            objectMapper.readTree(input).get("steps").forEach(step -> steps.put(step.get("id").asText(), step));
        }
        GameProfileProperties.Rules rules = serverRules();
        MatchCoordinator coordinator = new MatchCoordinator(scenario.setup("tutorial-examples", scenario.ruleSet(
                objectMapper, rules, 250)));
        TutorialDirector director = new TutorialDirector(scenario, coordinator, "token", rules.vision());
        // Steps the run below may skip, such as the hunt, still have to compile and fit in one run.
        for (JsonNode step : steps.values()) {
            if (step.hasNonNull("example")) {
                String id = step.get("id").asText();
                assertTrue(run(id, step.get("example").asText()).size() <= coordinator.maxBatchCommands(), id);
            }
        }

        List<String> sent = new ArrayList<>();
        Map<String, String> stepOfBatch = new HashMap<>();
        List<String> refused = new ArrayList<>();
        for (int tick = 0; tick < 20_000 && !director.view().finished(); tick++) {
            TutorialDirector.View view = director.view();
            if (view.waiting()) {
                assertTrue(coordinator.state().winnerTeamId() == null, "lost at " + view.id());
                if ("continue".equals(view.mode())) {
                    director.onContinue();
                    continue;
                }
                assertTrue(!sent.contains(view.id()), "the example of " + view.id() + " did not finish it: "
                        + view.hint() + " | " + describe(coordinator.state()));
                sent.add(view.id());
                if (view.id().equals("enemy-wave")) {
                    assertTrue(VisionFilter.apply(coordinator.state(), PLAYER, rules.vision()).hiddenIds()
                            .containsAll(List.of("raider-1", "raider-2", "raider-3")), "the wave starts in the light");
                }
                List<ActionCommand> commands = run(view.id(), steps.get(view.id()).get("example").asText());
                assertTrue(commands.size() <= coordinator.maxBatchCommands(),
                        view.id() + " sends " + commands.size() + " commands");
                String batchId = "batch-" + view.id();
                stepOfBatch.put(batchId, view.id());
                coordinator.enqueue(PLAYER, batchId, commands);
                director.onBatch();
                continue;
            }
            QueueTickResult result = coordinator.advanceTick();
            for (CommandRejection rejection : result.rejections()) {
                String step = stepOfBatch.get(rejection.batchId());
                // Commands left to a unit the enemy killed fail as they should.
                boolean died = rejection.error() == ErrorCode.UNIT_NOT_FOUND
                        && result.state().retiredUnitIds().contains(rejection.subjectId());
                if (PLAYER.equals(rejection.teamId()) && !died && !steps.get(step).path("done").has("rejected")) {
                    refused.add(step + ": " + rejection.subjectId() + " " + rejection.action() + " " + rejection.error());
                }
            }
            director.afterTick(result);
        }

        assertTrue(director.view().finished(), "stuck at " + director.view().id() + ": " + director.view().hint()
                + " | " + describe(coordinator.state()));
        assertEquals(List.of(), refused);
        assertTrue(coordinator.state().retiredUnitIds().containsAll(List.of("m9", "m10", "m11")),
                "the mines kill the whole squad: " + describe(coordinator.state()));
    }

    /** Compiles one example as the body of main and records the commands its calls make. */
    private List<ActionCommand> run(String step, String example) throws Exception {
        boolean whole = example.contains("public final class Main");
        String body = whole
                ? example.lines().filter(line -> line.startsWith("+")).map(line -> line.substring(1))
                .collect(Collectors.joining("\n"))
                : example;
        String className = "Step" + step.replace("-", "_");
        Path source = work.resolve("example");
        Files.createDirectories(source);
        Files.writeString(source.resolve("ExampleBot.java"), BOT_INTERFACE);
        Files.writeString(source.resolve(className + ".java"), """
                package example;
                import java.util.*;
                import java.util.stream.*;
                public final class %s {
                    public static void main(ExampleBot bot) {
                %s
                    }
                }
                """.formatted(className, body));
        Path classes = work.resolve("classes");
        int status = ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", classes.toString(),
                source.resolve("ExampleBot.java").toString(), source.resolve(className + ".java").toString());
        assertEquals(0, status, "the example of " + step + " does not compile");

        List<ActionCommand> commands = new ArrayList<>();
        try (URLClassLoader loader = new URLClassLoader(new java.net.URL[]{classes.toUri().toURL()},
                getClass().getClassLoader())) {
            Class<?> botType = loader.loadClass("example.ExampleBot");
            String[] selected = {null};
            Object bot = Proxy.newProxyInstance(loader, new Class<?>[]{botType}, (proxy, method, args) -> {
                Object[] a = args == null ? new Object[0] : args;
                String unit = selected[0];
                switch (method.getName()) {
                    case "select" -> selected[0] = (String) a[0];
                    case "go" -> commands.add(new MoveCommand(id(), PLAYER, unit, direction(a[0])));
                    case "hit" -> commands.add(switch (a.length) {
                        case 0 -> AttackCommand.nearest(id(), PLAYER, unit);
                        case 1 -> new AttackCommand(id(), PLAYER, unit, direction(a[0]));
                        default -> new AttackCommand(id(), PLAYER, unit, new Position((int) a[0], (int) a[1]));
                    });
                    case "mine" -> commands.add(new AutoHarvestCommand(id(), PLAYER, unit));
                    case "build" -> commands.add(new BuildCommand(id(), PLAYER, unit, (String) a[0],
                            BuildingType.valueOf(((String) a[1]).toUpperCase(Locale.ROOT)), direction(a[2])));
                    case "spawn" -> commands.add(new SpawnCommand(id(), PLAYER, unit, (String) a[0], (String) a[0],
                            ((String) a[1]).toUpperCase(Locale.ROOT), direction(a[2])));
                    default -> throw new IllegalStateException(method.getName());
                }
                return null;
            });
            loader.loadClass("example." + className).getMethod("main", botType).invoke(null, bot);
        }
        return commands;
    }

    private static Direction direction(Object value) {
        return Direction.valueOf(((String) value).toUpperCase(Locale.ROOT));
    }

    private String id() {
        return "e" + (++nextId);
    }

    private static String describe(MatchState state) {
        return "tick=" + state.simulationTick() + " units=" + state.units().stream().filter(unit -> unit.hp() > 0)
                .map(unit -> unit.id() + "@" + unit.position().x() + "," + unit.position().y() + ":" + unit.hp())
                .toList();
    }

    private static GameProfileProperties.Rules serverRules() throws IOException {
        var sources = new YamlPropertySourceLoader().load("rules", new ClassPathResource("game-rules.yml"));
        return new Binder(ConfigurationPropertySources.from(sources))
                .bind("game.profile.rules", GameProfileProperties.Rules.class)
                .get();
    }
}
