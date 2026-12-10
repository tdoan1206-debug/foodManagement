package com.foodmanagement.config;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Properties;

/** Local JDBC settings loaded from a file that is excluded from Git. */
public record DatabaseConfig(String url, String username, String password) {
    public DatabaseConfig {
        url = requireValue("db.url", url);
        username = requireValue("db.username", username);
        password = Objects.requireNonNull(password, "db.password must not be null");
        if (!url.startsWith("jdbc:mysql://")) {
            throw new IllegalArgumentException("db.url must start with jdbc:mysql://");
        }
        if (username.equals("CHANGE_ME") || password.equals("CHANGE_ME")) {
            throw new IllegalArgumentException("Replace CHANGE_ME in the local database.properties file.");
        }
    }

    public static DatabaseConfig loadDefault() {
        String configuredPath = System.getProperty("foodmanagement.config", "database.properties");
        return load(Path.of(configuredPath));
    }

    public static DatabaseConfig load(Path path) {
        Objects.requireNonNull(path, "path must not be null");
        if (!Files.isRegularFile(path)) {
            throw new IllegalStateException("Database configuration not found: " + path.toAbsolutePath()
                    + ". Copy src/main/resources/database.properties.example to database.properties and fill it locally.");
        }

        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(path)) {
            properties.load(reader);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read database configuration file: " + path.toAbsolutePath(), exception);
        }

        return new DatabaseConfig(
                properties.getProperty("db.url"),
                properties.getProperty("db.username"),
                properties.getProperty("db.password"));
    }

    private static String requireValue(String name, String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " is required in database.properties.");
        }
        return value.trim();
    }
}
