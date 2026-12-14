package service.impl;

import dao.ProductDAO;
import model.Product;
import service.ProductService;

import java.sql.SQLException;
import java.util.List;

public class ProductServiceImpl implements ProductService {
    private final ProductDAO productDAO;

    public ProductServiceImpl(ProductDAO productDAO) {
        this.productDAO = productDAO;
    }

    @Override
    public Product findById(String id) throws SQLException {
        Product product = productDAO.findById(id);
        if (product == null) {
            throw new IllegalArgumentException("Không tìm thấy sản phẩm!");
        }

        return product;
    }

    @Override
    public List<Product> getProducts() throws SQLException {
        return productDAO.findAll();
    }
}
