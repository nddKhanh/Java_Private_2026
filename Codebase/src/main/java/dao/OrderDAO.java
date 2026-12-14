package dao;

import model.Order;

import java.sql.SQLException;
import java.util.List;

// Khai báo các thao tác dữ liệu đơn hàng.
public interface OrderDAO {
    void addOrder(Order order) throws SQLException;

    // Trả về null nếu không có đơn hàng với mã này.
    Order findById(String id) throws SQLException;

    List<Order> findAll() throws SQLException;

    // Trả về false nếu không có dòng nào được cập nhật.
    boolean updateOrder(String oldId, Order order) throws SQLException;

    // Trả về false nếu không có dòng nào bị xóa.
    boolean deleteOrder(String id) throws SQLException;
}
