package dao;

import config.AppConfig;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DbConnection {
    public static Connection open() throws SQLException {
        // Lấy thông tin kết nối từ cấu hình dùng chung, không đọc lại file.
        AppConfig config = AppConfig.getInstance();
        return DriverManager.getConnection(
                config.getDbUrl(),
                config.getDbUsername(),
                config.getDbPassword());
    }
}
