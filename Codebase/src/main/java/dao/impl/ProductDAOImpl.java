package dao.impl;

import dao.DbConnection;
import dao.ProductDAO;
import model.Book;
import model.Cake;
import model.GeneralProduct;
import model.Product;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

// Đọc và ghi dữ liệu sản phẩm ở bảng products.
// Cột type cho biết sản phẩm là GeneralProduct, Book hay Cake.
public class ProductDAOImpl implements ProductDAO {

    @Override
    public void addProduct(Product product) throws SQLException {
        String sql = "INSERT INTO products (id, name, price, stock, type, author, brand)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (Connection connection = DbConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, product.getId());
            statement.setString(2, product.getName());
            statement.setDouble(3, product.getPrice());
            statement.setInt(4, product.getStock());

            if (product instanceof Book) {
                Book book = (Book) product;
                statement.setString(5, "BOOK");
                statement.setString(6, book.getAuthor());
                statement.setNull(7, Types.VARCHAR);
            } else if (product instanceof Cake) {
                Cake cake = (Cake) product;
                statement.setString(5, "CAKE");
                statement.setNull(6, Types.VARCHAR);
                statement.setString(7, cake.getBrand());
            } else {
                statement.setString(5, "GENERAL");
                statement.setNull(6, Types.VARCHAR);
                statement.setNull(7, Types.VARCHAR);
            }

            statement.executeUpdate();
        }
    }

    @Override
    public Product findById(String id) throws SQLException {
        String sql = "SELECT id, name, price, stock, type, author, brand FROM products WHERE id = ?";

        try (Connection connection = DbConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, id);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return null;
                }

                return createProduct(resultSet);
            }
        }
    }

    @Override
    public List<Product> findAll() throws SQLException {
        String sql = "SELECT id, name, price, stock, type, author, brand FROM products ORDER BY id";
        List<Product> products = new ArrayList<>();

        try (Connection connection = DbConnection.open();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {

            while (resultSet.next()) {
                Product product = createProduct(resultSet);
                products.add(product);
            }
        }

        return products;
    }

    // Tạo đúng class sản phẩm theo cột type của dòng hiện tại.
    private Product createProduct(ResultSet resultSet) throws SQLException {
        String id = resultSet.getString("id");
        String name = resultSet.getString("name");
        double price = resultSet.getDouble("price");
        int stock = resultSet.getInt("stock");
        String type = resultSet.getString("type");

        if (type.equals("BOOK")) {
            String author = resultSet.getString("author");
            return new Book(id, name, price, stock, author);
        }

        if (type.equals("CAKE")) {
            String brand = resultSet.getString("brand");
            return new Cake(id, name, price, stock, brand);
        }

        return new GeneralProduct(id, name, price, stock);
    }
}
