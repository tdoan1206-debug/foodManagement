package com.foodmanagement.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatabaseConfigTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void loadsLocalJdbcSettings() throws IOException {
        Path configFile = temporaryDirectory.resolve("database.properties");
        Files.writeString(configFile, "db.url=jdbc:mysql://localhost:3306/food_management\n"
                + "db.username=demo_user\ndb.password=local-only\n");

        DatabaseConfig config = DatabaseConfig.load(configFile);

        assertEquals("jdbc:mysql://localhost:3306/food_management", config.url());
        assertEquals("demo_user", config.username());
        assertEquals("local-only", config.password());
    }

    @Test
    void explainsMissingLocalConfiguration() {
        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> DatabaseConfig.load(temporaryDirectory.resolve("missing.properties")));

        assertTrue(exception.getMessage().contains("database.properties"));
        assertTrue(!exception.getMessage().toLowerCase().contains("password"));
    }

    @Test
    void rejectsPlaceholderCredentials() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> new DatabaseConfig("jdbc:mysql://localhost:3306/food_management", "CHANGE_ME", "CHANGE_ME"));

        assertTrue(exception.getMessage().contains("CHANGE_ME"));
    }
}
