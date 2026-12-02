import java.sql.SQLException;
import java.util.List;

public class ProductServiceImpl implements ProductService {
    private ProductDAO productDAO = new ProductDAO();

    @Override
    public void addProduct(Product product) throws SQLException {
        if (product == null) {
            throw new IllegalArgumentException("Sản phẩm không hợp lệ!");
        }

        productDAO.addProduct(product);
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
    public void printProducts() throws SQLException {
        List<Product> products = productDAO.findAll();

        if (products.isEmpty()) {
            System.out.println("Danh sách sản phẩm trống!");
            return;
        }

        for (Product product : products) {
            System.out.println(product.toString());
        }
    }
}
