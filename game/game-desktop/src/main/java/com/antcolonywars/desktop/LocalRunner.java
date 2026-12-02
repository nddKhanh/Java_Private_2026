package com.antcolonywars.desktop;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

/**
 * Compiles the saved {@code src/main/java/Main.java} of a player's project and runs it in a child JVM
 * against the given match; one run at a time.
 */
public final class LocalRunner implements AutoCloseable {
    static final String CLASS_NAME = "Main";
    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final int MAX_HEAP_MEGABYTES = 64;
    private static final int MAX_OUTPUT_BYTES = 64 * 1024;

    private final BotCompiler compiler = new BotCompiler();
    private final BotProcessRunner processRunner = new BotProcessRunner();
    private final AtomicBoolean running = new AtomicBoolean();

    /**
     * What the web sends: where the server is, which match, the player's session token and the project folder;
     * clearMain empties the body of main after a successful run, so the next run does not queue the same commands.
     */
    public record Request(String serverUrl, String matchId, String token, String projectDirectory, boolean clearMain) {
        public Request(String serverUrl, String matchId, String token, String projectDirectory) {
            this(serverUrl, matchId, token, projectDirectory, false);
        }
    }

    /** ok is false for a compile error, a failed run or a refused request; output is shown to the player. */
    public record Outcome(boolean ok, String output) {
    }

    public Outcome run(Request request) {
        Objects.requireNonNull(request, "request");
        if (blank(request.serverUrl()) || blank(request.matchId()) || blank(request.token())) {
            return new Outcome(false, "Thiếu địa chỉ server, mã trận hoặc phiên đăng nhập.");
        }
        Path source = sourceFile(request.projectDirectory());
        if (!Files.isRegularFile(source)) {
            return new Outcome(false, "Không tìm thấy " + source + ". Kiểm tra lại thư mục project.");
        }
        if (!running.compareAndSet(false, true)) {
            return new Outcome(false, "Lần chạy trước chưa xong, chờ một lát rồi bấm lại.");
        }
        String code;
        try {
            code = Files.readString(source, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            running.set(false);
            return new Outcome(false, "Không đọc được " + source + ": " + messageOf(exception));
        }
        try (BotCompilation compilation = compiler.compile(CLASS_NAME, code)) {
            if (!compilation.successful()) {
                return new Outcome(false, compilationOutput(compilation));
            }
            RunningBot bot = processRunner.start(new BotRunRequest(
                    CLASS_NAME, compilation.classesDirectory(), request.serverUrl().trim(), request.matchId().trim(),
                    request.token().trim(), TIMEOUT, MAX_HEAP_MEGABYTES, MAX_OUTPUT_BYTES
            ));
            BotRunResult result = bot.completion().get(TIMEOUT.toSeconds() + 10, TimeUnit.SECONDS);
            String output = runOutput(result);
            String cleared = result.successful() && request.clearMain() ? clearMain(source, code) : "";
            if (!cleared.isEmpty()) {
                output = output.isEmpty() ? cleared : output + System.lineSeparator() + cleared;
            }
            return new Outcome(result.successful(), output);
        } catch (IOException | ExecutionException | TimeoutException exception) {
            return new Outcome(false, "Không chạy được bot: " + messageOf(exception));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return new Outcome(false, "Lần chạy bị ngắt.");
        } finally {
            running.set(false);
        }
    }

    /**
     * Empties main in the saved file, keeping a copy of the code that ran in target/last-run of the project;
     * a file the player changed during the run is left alone. Returns a message only when main was not emptied.
     */
    private static String clearMain(Path source, String ran) {
        try {
            if (!Files.readString(source, StandardCharsets.UTF_8).equals(ran)) {
                return "Main.java đã đổi trong lúc chạy nên không được xóa.";
            }
            String cleared = MainBodyCleaner.clear(ran).orElse(null);
            if (cleared == null) {
                return "Không tìm thấy hàm main nên Main.java giữ nguyên.";
            }
            // source is <project>/src/main/java/Main.java.
            Path project = source.getParent().getParent().getParent().getParent();
            Path backup = project.resolve(Path.of("target", "last-run", CLASS_NAME + ".java"));
            Files.createDirectories(backup.getParent());
            Files.writeString(backup, ran, StandardCharsets.UTF_8);
            Files.writeString(source, cleared, StandardCharsets.UTF_8);
            return "";
        } catch (IOException exception) {
            return "Không xóa được code trong main: " + messageOf(exception);
        }
    }

    /** The template layout: the player's code lives in src/main/java/Main.java of the project folder. */
    static Path sourceFile(String projectDirectory) {
        Path project = blank(projectDirectory) ? defaultProject() : Path.of(projectDirectory.trim());
        return project.resolve(Path.of("src", "main", "java", CLASS_NAME + ".java")).toAbsolutePath().normalize();
    }

    /** student-bot-template next to the folder Desktop was started from. */
    static Path defaultProject() {
        return Path.of("student-bot-template").toAbsolutePath();
    }

    @Override
    public void close() {
        processRunner.close();
    }

    private static String compilationOutput(BotCompilation compilation) {
        String output = compilation.messages().stream()
                .map(message -> CLASS_NAME + ".java — " + ConsoleClassifier.describe(message))
                .collect(Collectors.joining(System.lineSeparator()));
        return output.isBlank() ? "Biên dịch thất bại." : output;
    }

    private static String runOutput(BotRunResult result) {
        StringBuilder output = new StringBuilder();
        append(output, withoutRunnerStatus(result.standardOutput()));
        append(output, result.standardError());
        if (result.timedOut()) {
            append(output, "Bot chạy quá " + TIMEOUT.toSeconds() + " giây và đã bị dừng.");
        } else if (output.isEmpty() && !result.successful()) {
            output.append("Bot dừng với mã lỗi ").append(result.exitCode()).append('.');
        }
        return output.toString();
    }

    /** The player's own output without the runner's connected and queued lines; the page reports each command. */
    static String withoutRunnerStatus(String text) {
        if (text == null) {
            return "";
        }
        return text.lines()
                .filter(line -> !line.startsWith("Đã kết nối. Đang chạy ") && !line.startsWith("Đã xếp "))
                .collect(Collectors.joining(System.lineSeparator()));
    }

    private static void append(StringBuilder output, String text) {
        if (text == null || text.isBlank()) {
            return;
        }
        if (!output.isEmpty()) {
            output.append(System.lineSeparator());
        }
        output.append(text.stripTrailing());
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static String messageOf(Throwable error) {
        Throwable cause = error instanceof ExecutionException && error.getCause() != null ? error.getCause() : error;
        String message = cause.getMessage();
        return message == null || message.isBlank() ? cause.getClass().getSimpleName() : message;
    }
}
