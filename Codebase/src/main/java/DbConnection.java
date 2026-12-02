import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public class DbConnection {
    public static Connection open() throws SQLException {
        Properties config = new Properties();
        try (InputStream input = DbConnection.class.getResourceAsStream(
                "/application.properties")) {
            if (input == null) {
                throw new SQLException("Không tìm thấy application.properties");
            }
            config.load(input);
        } catch (IOException e) {
            throw new SQLException("Không đọc được file cấu hình", e);
        }

        return DriverManager.getConnection(
                config.getProperty("db.url"),
                config.getProperty("db.username"),
                config.getProperty("db.password"));
    }
}
