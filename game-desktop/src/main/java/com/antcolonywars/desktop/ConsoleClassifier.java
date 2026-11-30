package com.antcolonywars.desktop;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Splits console text into colored lines and explains common compile errors in plain Vietnamese.
 * Pure functions, so the rules are tested without opening the JavaFX window.
 */
public final class ConsoleClassifier {
    /** javac message fragment (Locale.ROOT) and the plain explanation shown under it. */
    private static final List<String[]> COMPILE_HINTS = List.of(
            new String[]{"';' expected", "Thiếu dấu chấm phẩy ; ở cuối câu lệnh."},
            new String[]{"')' expected", "Thiếu dấu đóng ngoặc ). Kiểm tra số ngoặc mở và đóng trên dòng này."},
            new String[]{"'(' expected", "Thiếu dấu mở ngoặc ( sau tên hàm hoặc từ khóa if/for/while."},
            new String[]{"']' expected", "Thiếu dấu đóng ngoặc vuông ]."},
            new String[]{"<identifier> expected", "Java cần một tên (biến, hàm, kiểu) ở đây. Thường do câu lệnh nằm ngoài hàm."},
            new String[]{"reached end of file while parsing", "Thiếu dấu } đóng lớp hoặc hàm ở cuối file."},
            new String[]{"class, interface, enum, or record expected", "Có dấu } thừa, hoặc code nằm ngoài lớp."},
            new String[]{"cannot find symbol", "Tên biến, hàm hoặc lớp chưa khai báo hoặc gõ sai chính tả (Java phân biệt hoa thường)."},
            new String[]{"incompatible types", "Sai kiểu dữ liệu: giá trị bên phải không gán được cho biến bên trái."},
            new String[]{"missing return statement", "Hàm khai báo có giá trị trả về nhưng có nhánh chưa gặp return."},
            new String[]{"might not have been initialized", "Biến được dùng trước khi gán giá trị ban đầu."},
            new String[]{"is already defined", "Tên này đã được khai báo trước đó trong cùng phạm vi; hãy đổi tên."},
            new String[]{"unreachable statement", "Câu lệnh không bao giờ chạy tới vì nằm sau return, break hoặc vòng lặp vô hạn."},
            new String[]{"not a statement", "Dòng này không phải câu lệnh hợp lệ, ví dụ chỉ có một giá trị đứng riêng."},
            new String[]{"illegal start of expression", "Biểu thức bắt đầu sai chỗ, thường do thiếu hoặc thừa ngoặc ở dòng trên."},
            new String[]{"illegal start of type", "Code đặt sai chỗ, thường do câu lệnh nằm trực tiếp trong lớp thay vì trong hàm."},
            new String[]{"unreported exception", "Hàm này có thể ném lỗi; hãy bọc bằng try/catch hoặc thêm throws."},
            new String[]{"non-static", "Đang gọi thứ không static từ hàm static như main; hãy tạo đối tượng trước hoặc thêm static."},
            new String[]{"cannot be applied to", "Gọi hàm với số lượng hoặc kiểu tham số không khớp khai báo."},
            new String[]{"no suitable method found", "Không có phiên bản hàm nào nhận đúng các tham số đã truyền."},
            new String[]{"should be declared in a file named", "Lớp public phải trùng tên file; kiểm tra ô Bot class."},
            new String[]{"unclosed string literal", "Chuỗi thiếu dấu \" đóng."},
            new String[]{"possible lossy conversion", "Ép kiểu có thể mất dữ liệu, ví dụ double sang int; hãy ép kiểu rõ ràng."},
            new String[]{"bad operand types", "Phép toán dùng với kiểu không hợp lệ, ví dụ so sánh chuỗi với số."},
            new String[]{"else without if", "Có else nhưng không có if ngay trước đó; kiểm tra dấu ; hoặc } thừa."}
    );

    private ConsoleClassifier() {
    }

    /** Plain explanation for a javac message, when the message is a common one. */
    public static Optional<String> explain(String compilerMessage) {
        if (compilerMessage == null) {
            return Optional.empty();
        }
        return COMPILE_HINTS.stream()
                .filter(hint -> compilerMessage.contains(hint[0]))
                .map(hint -> hint[1])
                .findFirst();
    }

    /** Bot standard output: normal lines are grey, exceptions red and refused commands orange. */
    public static List<ConsoleLine> standardOutput(String text) {
        return lines(text, ConsoleLine.Level.INFO);
    }

    /** Bot standard error: red unless a line says a command was refused. */
    public static List<ConsoleLine> standardError(String text) {
        return lines(text, ConsoleLine.Level.ERROR);
    }

    /** Splits `text` into lines and gives each one the level its content implies, else `fallback`. */
    public static List<ConsoleLine> lines(String text, ConsoleLine.Level fallback) {
        List<ConsoleLine> lines = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return lines;
        }
        for (String line : text.stripTrailing().split("\\R")) {
            lines.add(new ConsoleLine(levelOf(line, fallback), line));
        }
        return lines;
    }

    /** Level implied by one line of output: refusals before exceptions, since refusals often carry an error code. */
    public static ConsoleLine.Level levelOf(String line, ConsoleLine.Level fallback) {
        String lower = line.toLowerCase(Locale.ROOT);
        if (lower.contains("bị từ chối") || lower.contains("rejected")) {
            return ConsoleLine.Level.REJECTED;
        }
        String trimmed = line.stripLeading();
        if (line.contains("Exception") || trimmed.startsWith("at ") || trimmed.startsWith("Caused by:")
                || trimmed.startsWith("... ") || line.contains("Error:")) {
            return ConsoleLine.Level.ERROR;
        }
        // BotRunnerMain prints these when the bot connected and its batch reached the queues.
        if (trimmed.startsWith("Đã kết nối") || trimmed.startsWith("Đã xếp")) {
            return ConsoleLine.Level.SUCCESS;
        }
        return fallback;
    }

    /** Console lines for one compiler message: the message, then a plain explanation when there is one. */
    public static List<ConsoleLine> compilation(CompilationMessage message) {
        ConsoleLine.Level level = message.kind() == CompilationMessage.Kind.ERROR
                ? ConsoleLine.Level.ERROR
                : ConsoleLine.Level.INFO;
        List<ConsoleLine> lines = new ArrayList<>();
        String[] parts = format(message).split("\\R");
        for (String part : parts) {
            lines.add(new ConsoleLine(level, part));
        }
        explain(message.message()).ifPresent(hint -> lines.add(new ConsoleLine(level, "   → " + hint)));
        return lines;
    }

    /** "Lỗi biên dịch dòng 5, cột 9: …" with the explanation on the next line, for the console and IntelliJ. */
    public static String describe(CompilationMessage message) {
        String text = format(message);
        return explain(message.message())
                .map(hint -> text + System.lineSeparator() + "   → " + hint)
                .orElse(text);
    }

    private static String format(CompilationMessage message) {
        String position = message.line() > 0
                ? " dòng " + message.line() + ", cột " + message.column()
                : "";
        String label = message.kind() == CompilationMessage.Kind.ERROR ? "Lỗi biên dịch" : "Thông báo biên dịch";
        return label + position + ": " + message.message();
    }
}
