package com.foodmanagement.config;

import java.nio.file.Files;
import java.nio.file.Path;

/** Configuration presence check for opt-in integration tests. */
public final class TestDatabaseSettings {
    private TestDatabaseSettings() { }

    public static boolean isConfigured() {
        boolean exists = Files.isRegularFile(Path.of(System.getProperty(
                "foodmanagement.testConfig", "database-test.properties")));
        if (!exists && Boolean.getBoolean("foodmanagement.integrationTest")) {
            throw new IllegalStateException("Missing integration test database configuration.");
        }
        return exists;
    }
}
