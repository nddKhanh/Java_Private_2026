package dao.impl;

import dao.CustomerDAO;
import dao.DbConnection;
import dao.OrderDAO;
import dao.ProductDAO;
import model.Customer;
import model.Order;
import model.Product;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

// Đọc và ghi dữ liệu đơn hàng ở bảng orders.
// Khách hàng và sản phẩm của đơn hàng được đọc qua CustomerDAO và ProductDAO.
public class OrderDAOImpl implements OrderDAO {
    private final CustomerDAO customerDAO;
    private final ProductDAO productDAO;

    public OrderDAOImpl(CustomerDAO customerDAO, ProductDAO productDAO) {
        this.customerDAO = customerDAO;
        this.productDAO = productDAO;
    }

    @Override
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

    @Override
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

    @Override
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
    @Override
    public boolean updateOrder(String oldId, Order order) throws SQLException {
        String sql = "UPDATE orders SET id = ?, customer_id = ?, product_id = ?, quantity = ? WHERE id = ?";

        try (Connection connection = DbConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, order.getId());
            statement.setString(2, order.getCustomer().getId());
            statement.setString(3, order.getProduct().getId());
            statement.setInt(4, order.getQuantity());
            statement.setString(5, oldId);

            int updatedRows = statement.executeUpdate();
            return updatedRows > 0;
        }
    }

    @Override
    public boolean deleteOrder(String id) throws SQLException {
        String sql = "DELETE FROM orders WHERE id = ?";

        try (Connection connection = DbConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, id);

            int deletedRows = statement.executeUpdate();
            return deletedRows > 0;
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
