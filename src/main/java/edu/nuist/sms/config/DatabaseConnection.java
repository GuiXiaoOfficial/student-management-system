package edu.nuist.sms.config;

import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class DatabaseConnection {
    private DatabaseConnection() {
    }

    /**
     * 创建 JDBC 连接。调用者负责使用 try-with-resources 关闭连接。
     */
    public static Connection open() throws IOException, SQLException {
        DatabaseConfig config = DatabaseConfig.load();
        try {
            return DriverManager.getConnection(config.url(), config.username(), config.password());
        } catch (SQLException exception) {
            throw new SQLException("无法连接数据库，请检查 MySQL 服务和本地数据库配置。",
                    exception.getSQLState(), exception.getErrorCode(), exception);
        }
    }
}
