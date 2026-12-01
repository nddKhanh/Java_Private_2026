package com.antcolonywars.desktop;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MainBodyCleanerTest {
    @Test
    void emptiesMainAndKeepsTheRestOfTheFile() {
        String source = String.join("\n",
                "import com.antcolonywars.sdk.Bot;",
                "",
                "public final class Main {",
                "    public static void main(Bot bot) {",
                "        bot.select(\"w1\");",
                "        for (int i = 0; i < 3; i++) { bot.go(1); }",
                "        System.out.println(\"} not a brace {\"); // }",
                "        char c = '}';",
                "    }",
                "",
                "    static int helper() { return 1; }",
                "}");

        String cleared = MainBodyCleaner.clear(source).orElseThrow();

        assertEquals(String.join("\n",
                "import com.antcolonywars.sdk.Bot;",
                "",
                "public final class Main {",
                "    public static void main(Bot bot) {",
                "        ",
                "    }",
                "",
                "    static int helper() { return 1; }",
                "}"), cleared);
    }

    @Test
    void runnerStatusLinesAreLeftOutOfThePlayersOutput() {
        assertEquals("Xin chào", LocalRunner.withoutRunnerStatus(String.join("\n",
                "Đã kết nối. Đang chạy Main.", "Xin chào", "Đã xếp 3 lệnh vào hàng chờ; mỗi bot chạy một lệnh mỗi nhịp.")));
    }

    @Test
    void leavesAFileWithoutMainAlone() {
        assertTrue(MainBodyCleaner.clear("class Other {}").isEmpty());
    }
}
