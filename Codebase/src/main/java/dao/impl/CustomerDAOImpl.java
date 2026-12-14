package dao.impl;

import dao.CustomerDAO;
import dao.DbConnection;
import model.Customer;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

// Đọc và ghi dữ liệu khách hàng ở bảng customers.
public class CustomerDAOImpl implements CustomerDAO {

    @Override
    public void addCustomer(Customer customer) throws SQLException {
        String sql = "INSERT INTO customers (id, name, phone) VALUES (?, ?, ?)";

        try (Connection connection = DbConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, customer.getId());
            statement.setString(2, customer.getName());
            statement.setString(3, customer.getPhone());

            statement.executeUpdate();
        }
    }

    @Override
    public Customer findById(String id) throws SQLException {
        String sql = "SELECT id, name, phone FROM customers WHERE id = ?";

        try (Connection connection = DbConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, id);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return null;
                }

                String customerId = resultSet.getString("id");
                String name = resultSet.getString("name");
                String phone = resultSet.getString("phone");

                return new Customer(customerId, name, phone);
            }
        }
    }
}
