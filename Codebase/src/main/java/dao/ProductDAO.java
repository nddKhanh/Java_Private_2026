package dao;

import model.Product;

import java.sql.SQLException;
import java.util.List;

// Khai báo các thao tác dữ liệu sản phẩm.
public interface ProductDAO {
    void addProduct(Product product) throws SQLException;

    // Trả về null nếu không có sản phẩm với mã này.
    Product findById(String id) throws SQLException;

    List<Product> findAll() throws SQLException;
}
