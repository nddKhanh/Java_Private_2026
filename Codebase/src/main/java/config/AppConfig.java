package config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

// Singleton: đọc application.properties một lần, dùng chung cho cả chương trình.
public class AppConfig {
    private static AppConfig instance;

    private final Properties properties = new Properties();

    private AppConfig() {
        try (InputStream input = AppConfig.class.getResourceAsStream("/application.properties")) {
            if (input == null) {
                throw new IllegalStateException("Không tìm thấy application.properties");
            }
            properties.load(input);
        } catch (IOException e) {
            throw new IllegalStateException("Không đọc được file cấu hình", e);
        }
    }

    public static AppConfig getInstance() {
        if (instance == null) {
            instance = new AppConfig();
        }
        return instance;
    }

    public String getDbUrl() {
        return properties.getProperty("db.url");
    }

    public String getDbUsername() {
        return properties.getProperty("db.username");
    }

    public String getDbPassword() {
        return properties.getProperty("db.password");
    }

    // Dùng cho phần mở rộng: "jdbc" (mặc định) hoặc "memory".
    public String getDaoType() {
        return properties.getProperty("dao.type", "jdbc");
    }
}
