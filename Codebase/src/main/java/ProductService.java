import java.sql.SQLException;

public interface ProductService {
    void addProduct(Product product) throws SQLException;
    Product findById(String id) throws SQLException;
    void printProducts() throws SQLException;
}
