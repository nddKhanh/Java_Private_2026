package com.antcolonywars.desktop;


import com.antcolonywars.client.GameClient;
import com.antcolonywars.client.GameState;
import com.antcolonywars.core.Unit;
import com.antcolonywars.server.GameServerApplication;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;

import java.nio.file.Path;
import java.time.Duration;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(
        classes = GameServerApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:desktop-integration",
                "game.profile.limits.tick-millis=50",
                // Pins the starter worker next to its headquarters so scripted moves stay deterministic.
                "game.profile.starter-pack.units[0].type=WORKER",
                "game.profile.starter-pack.units[0].dx=1",
                "game.profile.starter-pack.units[0].dy=0"
        }
)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class DesktopBotIntegrationTest {
    @LocalServerPort
    private int port;

    @Test
    void compiledSourceRunsInChildJvmAndMovesServerState() throws Exception {
        BotCompiler compiler = new BotCompiler();
        try (BotCompilation compilation = compiler.compile("MovingBot", BotCompilerTest.validSource("MovingBot"));
             BotProcessRunner runner = new BotProcessRunner()) {
            assertTrue(compilation.successful());

            BotRunResult result = runner.start(request(compilation, "blue-token", Duration.ofSeconds(10)))
                    .completion()
                    .get(15, TimeUnit.SECONDS);

            assertTrue(result.successful(), result.standardError());
            assertTrue(result.standardOutput().contains("moves-complete"));
            try (GameClient observer = GameClient.connect(serverUrl(), "blue-token")) {
                GameState state = awaitRevision(observer, 3);
                int x = state.snapshot().units().stream()
                        .filter(unit -> unit.id().equals("worker-blue"))
                        .map(Unit::position)
                        .mapToInt(position -> position.x())
                        .findFirst()
                        .orElseThrow();
                assertEquals(4, x);
            }
        }
    }

    @Test
    void studentMainUsesShortApiAndSubmitsOneBatch() throws Exception {
        String source = """
                import com.antcolonywars.sdk.Bot;

                public final class Main {
                    public static void main(Bot bot) {
                        bot.select("worker-blue");
                        bot.go(2);
                        bot.go(3);
                        bot.go(3);
                        bot.mine();
                        bot.select("hq-blue");
                        bot.spawn("worker-blue-2", "WORKER", 3);
                        bot.select("worker-blue-2");
                        bot.stay();
                    }
                }
                """;
        BotCompiler compiler = new BotCompiler();
        try (BotCompilation compilation = compiler.compile("Main", source);
             BotProcessRunner runner = new BotProcessRunner()) {
            BotRunResult result = runner.start(request(compilation, "blue-token", Duration.ofSeconds(10)))
                    .completion()
                    .get(15, TimeUnit.SECONDS);

            assertTrue(result.successful(), result.standardError());
            try (GameClient observer = GameClient.connect(serverUrl(), "blue-token")) {
                assertEquals(0, awaitRevision(observer, 6).snapshot().units().stream()
                        .filter(unit -> unit.id().equals("worker-blue-2"))
                        .findFirst().orElseThrow().position().x());
            }
        }
    }

    @Test
    void studentExceptionDiscardsIncompleteBatch() throws Exception {
        String source = """
                import com.antcolonywars.sdk.Bot;

                public final class FailingMain {
                    public static void main(Bot bot) {
                        bot.select("worker-blue");
                        bot.go(2);
                        throw new IllegalStateException("lỗi giữa batch");
                    }
                }
                """;
        BotCompiler compiler = new BotCompiler();
        try (BotCompilation compilation = compiler.compile("FailingMain", source);
             BotProcessRunner runner = new BotProcessRunner()) {
            BotRunResult result = runner.start(request(compilation, "blue-token", Duration.ofSeconds(10)))
                    .completion()
                    .get(15, TimeUnit.SECONDS);

            assertFalse(result.successful());
            assertTrue(result.standardError().contains("lỗi giữa batch"));
            try (GameClient observer = GameClient.connect(serverUrl(), "blue-token")) {
                assertEquals(0, observer.getLatestState().revision());
                assertEquals(1, observer.getLatestState().snapshot().units().stream()
                        .filter(unit -> unit.id().equals("worker-blue"))
                        .findFirst().orElseThrow().position().x());
            }
        }
    }

    @Test
    void timeoutTerminatesInfiniteLoopWithoutStoppingDesktopProcess() throws Exception {
        BotCompiler compiler = new BotCompiler();
        try (BotCompilation compilation = compiler.compile("EndlessBot", endlessSource("EndlessBot"));
             BotProcessRunner runner = new BotProcessRunner()) {
            BotRunResult result = runner.start(request(compilation, "blue-token", Duration.ofSeconds(3)))
                    .completion()
                    .get(8, TimeUnit.SECONDS);

            assertTrue(result.timedOut());
            assertFalse(result.successful());
        }
    }

    @Test
    void stopTerminatesRunningChildJvm() throws Exception {
        BotCompiler compiler = new BotCompiler();
        try (BotCompilation compilation = compiler.compile("StoppableBot", endlessSource("StoppableBot"));
             BotProcessRunner runner = new BotProcessRunner()) {
            RunningBot process = runner.start(request(compilation, "blue-token", Duration.ofSeconds(30)));
            assertTrue(process.isAlive());

            process.stop();
            BotRunResult result = process.completion().get(5, TimeUnit.SECONDS);

            assertTrue(result.stopped());
            assertFalse(result.successful());
        }
    }

    @Test
    void invalidTokenFailsWithoutLeakingCredentialToOutput() throws Exception {
        BotCompiler compiler = new BotCompiler();
        String token = "private-invalid-token";
        try (BotCompilation compilation = compiler.compile("RejectedBot", BotCompilerTest.validSource("RejectedBot"));
             BotProcessRunner runner = new BotProcessRunner()) {
            BotRunResult result = runner.start(request(compilation, token, Duration.ofSeconds(5)))
                    .completion()
                    .get(10, TimeUnit.SECONDS);

            assertEquals(4, result.exitCode());
            assertFalse(result.standardOutput().contains(token));
            assertFalse(result.standardError().contains(token));
            assertTrue(result.standardError().contains("CONNECTION_FAILED"));
        }
    }

    @Test
    void explicitMatchCodeIsPassedToChildJvm() throws Exception {
        BotCompiler compiler = new BotCompiler();
        try (BotCompilation compilation = compiler.compile("WrongMatchBot", BotCompilerTest.validSource("WrongMatchBot"));
             BotProcessRunner runner = new BotProcessRunner()) {
            BotRunResult result = runner.start(request(
                            compilation, "blue-token", "missing-match", Duration.ofSeconds(5)))
                    .completion()
                    .get(10, TimeUnit.SECONDS);

            assertEquals(4, result.exitCode());
            assertTrue(result.standardError().contains("CONNECTION_FAILED"));
        }
    }

    @Test
    void webRunCompilesTheSavedMainAndMovesTheWorker() throws Exception {
        Path project = savedProject("""
                import com.antcolonywars.sdk.Bot;
                public final class Main {
                    public static void main(Bot bot) {
                        bot.select("worker-blue");
                        bot.go(2);
                    }
                }
                """);
        try (LocalRunner runner = new LocalRunner(); LocalRunServer server = new LocalRunServer(runner::run, 0)) {
            server.start();

            HttpResponse<String> response = postRun(server, "http://192.168.1.20:5173", project);

            assertEquals(200, response.statusCode());
            assertEquals("http://192.168.1.20:5173", response.headers().firstValue("Access-Control-Allow-Origin").orElse(""));
            assertTrue(new ObjectMapper().readTree(response.body()).path("ok").asBoolean(), response.body());
            try (GameClient observer = GameClient.connect(serverUrl(), "blue-token")) {
                assertEquals(2, awaitRevision(observer, 1).snapshot().units().stream()
                        .filter(unit -> unit.id().equals("worker-blue"))
                        .findFirst().orElseThrow().position().x());
            }
        }
    }

    @Test
    void webRunReturnsCompileErrorsAndRefusesPagesOutsideTheLocalNetwork() throws Exception {
        Path project = savedProject("public final class Main { void broken( }");
        try (LocalRunner runner = new LocalRunner(); LocalRunServer server = new LocalRunServer(runner::run, 0)) {
            server.start();

            HttpResponse<String> broken = postRun(server, "http://127.0.0.1:5173", project);
            HttpResponse<String> foreign = postRun(server, "https://example.com", project);
            HttpResponse<String> preflight = HttpClient.newHttpClient().send(
                    HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.port() + "/run"))
                            .header("Origin", "http://localhost:5173")
                            .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                            .build(),
                    HttpResponse.BodyHandlers.ofString()
            );

            var result = new ObjectMapper().readTree(broken.body());
            assertFalse(result.path("ok").asBoolean());
            assertTrue(result.path("output").asText().contains("Main.java"), broken.body());
            assertEquals(403, foreign.statusCode());
            assertEquals("true", preflight.headers().firstValue("Access-Control-Allow-Private-Network").orElse(""));
        }
    }

    private Path savedProject(String mainSource) throws Exception {
        Path project = java.nio.file.Files.createTempDirectory("acw-project-");
        Path source = project.resolve(Path.of("src", "main", "java", "Main.java"));
        java.nio.file.Files.createDirectories(source.getParent());
        java.nio.file.Files.writeString(source, mainSource);
        return project;
    }

    private HttpResponse<String> postRun(LocalRunServer server, String origin, Path project) throws Exception {
        String body = new ObjectMapper().writeValueAsString(Map.of(
                "serverUrl", serverUrl(),
                "matchId", "match-default",
                "token", "blue-token",
                "projectDirectory", project.toString()
        ));
        return HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.port() + "/run"))
                        .header("Content-Type", "application/json")
                        .header("Origin", origin)
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build(),
                HttpResponse.BodyHandlers.ofString()
        );
    }

    /** Queued commands run one per tick after the bot process ends, so observers wait for their revision. */
    private static GameState awaitRevision(GameClient observer, long revision) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (System.nanoTime() < deadline) {
            GameState state = observer.getLatestState();
            if (state.revision() >= revision) {
                return state;
            }
            Thread.sleep(20);
        }
        throw new AssertionError("Timed out waiting for revision " + revision);
    }

    private BotRunRequest request(BotCompilation compilation, String token, Duration timeout) {
        return request(compilation, token, "", timeout);
    }

    private BotRunRequest request(BotCompilation compilation, String token, String matchId, Duration timeout) {
        return new BotRunRequest(
                compilation.className(),
                compilation.classesDirectory(),
                serverUrl(),
                matchId,
                token,
                timeout,
                64,
                16 * 1024
        );
    }

    private String serverUrl() {
        return "ws://localhost:" + port + "/game";
    }

    private String endlessSource(String className) {
        return """
                import com.antcolonywars.bot.BotProgram;
                import com.antcolonywars.bot.GameBot;

                public final class %s implements BotProgram {
                    public void run(GameBot bot) {
                        while (true) {
                            Thread.onSpinWait();
                        }
                    }
                }
                """.formatted(className);
    }
}
