package edu.nuist.sms.config;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Properties;

public final class DatabaseConfig {
    private final String url;
    private final String username;
    private final String password;

    private DatabaseConfig(String url, String username, String password) {
        this.url = url;
        this.username = username;
        this.password = password;
    }

    public static DatabaseConfig load() throws IOException {
        return load(Path.of("db.properties"));
    }

    static DatabaseConfig load(Path file) throws IOException {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file)) {
            properties.load(reader);
        } catch (NoSuchFileException exception) {
            throw new IOException("未找到 db.properties，请复制 db.properties.example 并填写本地配置。", exception);
        } catch (IOException | IllegalArgumentException exception) {
            throw new IOException("无法读取 db.properties，请检查文件权限和格式。", exception);
        }

        String url = properties.getProperty("db.url", "").strip();
        String username = properties.getProperty("db.username", "").strip();
        String password = properties.getProperty("db.password", "");
        if (url.isEmpty() || username.isEmpty() || password.isEmpty()) {
            throw new IOException("请在 db.properties 中填写 db.url、db.username 和 db.password。");
        }
        return new DatabaseConfig(url, username, password);
    }

    String url() {
        return url;
    }

    String username() {
        return username;
    }

    String password() {
        return password;
    }
}
