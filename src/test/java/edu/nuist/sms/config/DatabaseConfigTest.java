package edu.nuist.sms.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatabaseConfigTest {
    @TempDir
    Path directory;

    @Test
    void readsUtf8PropertiesWithoutTrimmingPassword() throws IOException {
        String dummyPassword = "测试专用 #=abcd ";
        Path file = Files.writeString(directory.resolve("db.properties"),
                "db.url=jdbc:mysql://127.0.0.1:3306/sms_db\n"
                        + "db.username= sms_app \n"
                        + "db.password=" + dummyPassword + "\n");

        DatabaseConfig config = DatabaseConfig.load(file);

        assertEquals("jdbc:mysql://127.0.0.1:3306/sms_db", config.url());
        assertEquals("sms_app", config.username());
        assertEquals(dummyPassword, config.password());
    }

    @Test
    void reportsMissingConfiguration() {
        IOException exception = assertThrows(IOException.class,
                () -> DatabaseConfig.load(directory.resolve("db.properties")));

        assertTrue(exception.getMessage().contains("db.properties.example"));
    }

    @Test
    void rejectsEmptyPassword() throws IOException {
        Path file = Files.writeString(directory.resolve("db.properties"),
                "db.url=jdbc:mysql://127.0.0.1:3306/sms_db\n"
                        + "db.username=sms_app\n"
                        + "db.password=\n");

        IOException exception = assertThrows(IOException.class, () -> DatabaseConfig.load(file));

        assertTrue(exception.getMessage().contains("db.password"));
    }
}
