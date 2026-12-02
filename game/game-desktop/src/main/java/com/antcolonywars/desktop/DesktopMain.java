package com.antcolonywars.desktop;

import java.io.IOException;
import java.util.concurrent.CountDownLatch;

/** Runs in the background so the game web page can compile and run the player's saved Main.java. */
public final class DesktopMain {
    private DesktopMain() {
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        LocalRunner runner = new LocalRunner();
        LocalRunServer server = new LocalRunServer(request -> {
            System.out.println("Đang biên dịch và chạy " + LocalRunner.sourceFile(request.projectDirectory()));
            LocalRunner.Outcome outcome = runner.run(request);
            System.out.println(outcome.ok() ? "Xong." : "Lỗi:" + System.lineSeparator() + outcome.output());
            return outcome;
        }, LocalRunServer.PORT);
        try {
            server.start();
        } catch (java.net.BindException alreadyRunning) {
            // Usually a second Desktop started on the same machine; the first one keeps serving the page.
            System.out.println("Cổng " + LocalRunServer.PORT + " đang bận: có thể Desktop đã chạy sẵn trong một cửa sổ khác.");
            System.out.println("Nếu trang trận đấu báo Desktop đang chạy thì cứ dùng cửa sổ đó; nếu không, đóng chương trình đang giữ cổng rồi chạy lại.");
            runner.close();
            System.exit(1);
            return;
        }
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.close();
            runner.close();
        }));
        System.out.println("Desktop đã sẵn sàng tại 127.0.0.1:" + LocalRunServer.PORT + ".");
        System.out.println("Thư mục project mặc định: " + LocalRunner.defaultProject());
        System.out.println("Giữ cửa sổ này mở, viết code trong Main.java, lưu lại rồi bấm Chạy trên trang trận đấu.");
        new CountDownLatch(1).await();
    }
}
