package dao;

import model.Customer;

import java.sql.SQLException;

// Khai báo các thao tác dữ liệu khách hàng.
public interface CustomerDAO {
    void addCustomer(Customer customer) throws SQLException;

    // Trả về null nếu không có khách hàng với mã này.
    Customer findById(String id) throws SQLException;
}
