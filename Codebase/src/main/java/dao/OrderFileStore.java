package dao;

import model.Order;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

// Đọc và ghi danh sách đơn hàng ở file orders.txt, mỗi dòng có dạng: O01|C01|P01|2
public class OrderFileStore {
    private static final String FILE_NAME = "orders.txt";

    public void writeOrders(List<Order> orders) throws IOException {
        Path path = Path.of(FILE_NAME);

        try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            for (Order order : orders) {
                String line = order.getId()
                        + "|" + order.getCustomer().getId()
                        + "|" + order.getProduct().getId()
                        + "|" + order.getQuantity();

                writer.write(line);
                writer.newLine();
            }
        }
    }

    public List<String> readLines() throws IOException {
        Path path = Path.of(FILE_NAME);
        List<String> lines = new ArrayList<>();

        try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            String line = reader.readLine();

            while (line != null) {
                lines.add(line);
                line = reader.readLine();
            }
        }

        return lines;
    }
}
