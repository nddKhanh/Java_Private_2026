import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

// Đọc và ghi dữ liệu đơn hàng ở bảng orders.
// Khách hàng và sản phẩm của đơn hàng được đọc qua CustomerDAO và ProductDAO.
public class OrderDAO {
    private CustomerDAO customerDAO = new CustomerDAO();
    private ProductDAO productDAO = new ProductDAO();

    public void addOrder(Order order) throws SQLException {
        String sql = "INSERT INTO orders (id, customer_id, product_id, quantity) VALUES (?, ?, ?, ?)";

        try (Connection connection = DbConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, order.getId());
            statement.setString(2, order.getCustomer().getId());
            statement.setString(3, order.getProduct().getId());
            statement.setInt(4, order.getQuantity());

            statement.executeUpdate();
        }
    }

    // Trả về null nếu không có đơn hàng với mã này.
    public Order findById(String id) throws SQLException {
        String sql = "SELECT id, customer_id, product_id, quantity FROM orders WHERE id = ?";

        try (Connection connection = DbConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, id);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return null;
                }

                return createOrder(resultSet);
            }
        }
    }

    public List<Order> findAll() throws SQLException {
        String sql = "SELECT id, customer_id, product_id, quantity FROM orders ORDER BY id";
        List<Order> orders = new ArrayList<>();

        try (Connection connection = DbConnection.open();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {

            while (resultSet.next()) {
                Order order = createOrder(resultSet);
                orders.add(order);
            }
        }

        return orders;
    }

    // oldId là mã đơn hàng trước khi sửa, dùng để tìm đúng dòng cần cập nhật.
    public void updateOrder(String oldId, Order order) throws SQLException {
        String sql = "UPDATE orders SET id = ?, customer_id = ?, product_id = ?, quantity = ? WHERE id = ?";

        try (Connection connection = DbConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, order.getId());
            statement.setString(2, order.getCustomer().getId());
            statement.setString(3, order.getProduct().getId());
            statement.setInt(4, order.getQuantity());
            statement.setString(5, oldId);

            int updatedRows = statement.executeUpdate();
            if (updatedRows == 0) {
                throw new IllegalArgumentException("Không tìm thấy đơn hàng!");
            }
        }
    }

    public void deleteOrder(String id) throws SQLException {
        String sql = "DELETE FROM orders WHERE id = ?";

        try (Connection connection = DbConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, id);

            int deletedRows = statement.executeUpdate();
            if (deletedRows == 0) {
                throw new IllegalArgumentException("Không tìm thấy đơn hàng!");
            }
        }
    }

    // Tạo Order từ dòng hiện tại, lấy khách hàng và sản phẩm theo mã đã lưu.
    private Order createOrder(ResultSet resultSet) throws SQLException {
        String id = resultSet.getString("id");
        String customerId = resultSet.getString("customer_id");
        String productId = resultSet.getString("product_id");
        int quantity = resultSet.getInt("quantity");

        Customer customer = customerDAO.findById(customerId);
        Product product = productDAO.findById(productId);

        return new Order(id, customer, product, quantity);
    }
}
