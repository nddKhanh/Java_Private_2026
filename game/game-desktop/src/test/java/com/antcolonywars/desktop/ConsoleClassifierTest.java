package com.antcolonywars.desktop;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsoleClassifierTest {
    @Test
    void botOutputIsGreyExceptionsRedAndRefusalsOrange() {
        List<ConsoleLine> lines = ConsoleClassifier.standardOutput(String.join("\n",
                "Revision đầu batch: 12",
                "Lệnh MOVE của unit-1 bị từ chối: ô đã có quân",
                "Exception in thread \"main\" com.antcolonywars.client.GameClientException: Timed out",
                "\tat com.antcolonywars.client.GameClient.awaitIdle(GameClient.java:271)",
                "Caused by: java.io.IOException: closed"
        ));

        assertEquals(List.of(
                ConsoleLine.Level.INFO,
                ConsoleLine.Level.REJECTED,
                ConsoleLine.Level.ERROR,
                ConsoleLine.Level.ERROR,
                ConsoleLine.Level.ERROR
        ), lines.stream().map(ConsoleLine::level).toList());
        assertEquals("Revision đầu batch: 12", lines.getFirst().text());
    }

    @Test
    void standardErrorIsRedUnlessItReportsARefusedCommand() {
        List<ConsoleLine> lines = ConsoleClassifier.standardError("Lỗi gửi Desktop: Connection refused\nCommand rejected: CELL_OCCUPIED\n");

        assertEquals(ConsoleLine.Level.ERROR, lines.get(0).level());
        assertEquals(ConsoleLine.Level.REJECTED, lines.get(1).level());
        assertEquals(2, lines.size());
    }

    @Test
    void runnerMessagesGetTheirColors() {
        List<ConsoleLine> out = ConsoleClassifier.standardOutput(
                "Đã kết nối. Đang chạy Main.\nĐã xếp 5 lệnh vào hàng chờ; mỗi bot chạy một lệnh mỗi nhịp, theo dõi trên bản đồ.");
        List<ConsoleLine> err = ConsoleClassifier.standardError(
                "Bị từ chối: lệnh 3, worker-1 MOVE: Ô đích đang bị chiếm.\nLỗi bot [TIMEOUT]: Timed out");

        assertEquals(List.of(ConsoleLine.Level.SUCCESS, ConsoleLine.Level.SUCCESS), out.stream().map(ConsoleLine::level).toList());
        assertEquals(List.of(ConsoleLine.Level.REJECTED, ConsoleLine.Level.ERROR), err.stream().map(ConsoleLine::level).toList());
    }

    @Test
    void blankOutputAddsNoLines() {
        assertTrue(ConsoleClassifier.standardOutput("  \n").isEmpty());
        assertTrue(ConsoleClassifier.standardError(null).isEmpty());
    }

    @Test
    void compileErrorShowsLineNumberAndAPlainExplanation() {
        CompilationMessage message = new CompilationMessage(CompilationMessage.Kind.ERROR, 7, 18, "';' expected");

        List<ConsoleLine> lines = ConsoleClassifier.compilation(message);

        assertEquals(2, lines.size());
        assertEquals("Lỗi biên dịch dòng 7, cột 18: ';' expected", lines.get(0).text());
        assertTrue(lines.get(1).text().contains("Thiếu dấu chấm phẩy"));
        assertTrue(lines.stream().allMatch(line -> line.level() == ConsoleLine.Level.ERROR));
        assertTrue(ConsoleClassifier.describe(message).contains("dòng 7") && ConsoleClassifier.describe(message).contains("chấm phẩy"));
    }

    @Test
    void multiLineCompilerMessagesKeepEveryLineAndStillGetAHint() {
        CompilationMessage message = new CompilationMessage(CompilationMessage.Kind.ERROR, 3, 9,
                "cannot find symbol\n  symbol:   variable hq\n  location: class Main");

        List<ConsoleLine> lines = ConsoleClassifier.compilation(message);

        assertEquals(4, lines.size());
        assertEquals("  symbol:   variable hq", lines.get(1).text());
        assertTrue(lines.get(3).text().contains("chưa khai báo"));
    }

    @Test
    void unknownMessagesAndWarningsHaveNoHintAndWarningsStayGrey() {
        CompilationMessage warning = new CompilationMessage(CompilationMessage.Kind.WARNING, 2, 1, "some unusual warning");

        List<ConsoleLine> lines = ConsoleClassifier.compilation(warning);

        assertEquals(1, lines.size());
        assertEquals(ConsoleLine.Level.INFO, lines.getFirst().level());
        assertTrue(ConsoleClassifier.explain("some unusual warning").isEmpty());
    }
}
