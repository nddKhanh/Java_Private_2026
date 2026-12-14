package controller;

import model.Product;
import service.ProductService;

import java.sql.SQLException;

// Nhận yêu cầu liên quan đến sản phẩm, gọi Service và trả nội dung cần hiển thị.
public class ProductController {
    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    public String checkExpensive(String productId) {
        try {
            Product product = productService.findById(productId);

            if (product.isExpensive()) {
                return "Sản phẩm đắt";
            }
            return "Sản phẩm không đắt";
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        } catch (SQLException e) {
            return "Lỗi cơ sở dữ liệu: " + e.getMessage();
        }
    }
}
