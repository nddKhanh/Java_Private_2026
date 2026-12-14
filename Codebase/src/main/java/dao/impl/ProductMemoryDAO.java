package dao.impl;

import dao.ProductDAO;
import model.GeneralProduct;
import model.Product;

import java.util.ArrayList;
import java.util.List;

// Lưu sản phẩm trong bộ nhớ, dùng để chạy thử HitShop không cần MySQL.
public class ProductMemoryDAO implements ProductDAO {
    private final List<Product> products = new ArrayList<>();

    public ProductMemoryDAO() {
        products.add(new GeneralProduct("P01", "Áo thun", 150000, 20));
        products.add(new GeneralProduct("P02", "Bình nước", 50000, 10));
    }

    @Override
    public void addProduct(Product product) {
        products.add(product);
    }

    @Override
    public Product findById(String id) {
        for (Product product : products) {
            if (product.getId().equals(id)) {
                return product;
            }
        }
        return null;
    }

    @Override
    public List<Product> findAll() {
        return new ArrayList<>(products);
    }
}
