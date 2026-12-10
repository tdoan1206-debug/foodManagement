package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConfig;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class DatabaseIntegrationTest {
    private boolean localDatabaseConfigured() {
        return Boolean.getBoolean("foodmanagement.integrationTest")
                && Files.isRegularFile(Path.of("database.properties"));
    }

    @Test
    void connectsAndReadsMySqlServerInfo() throws Exception {
        Assumptions.assumeTrue(localDatabaseConfigured(),
                "NOT TESTED: set -Dfoodmanagement.integrationTest=true and configure database.properties");

        DatabaseHealthDao.DatabaseInfo info = new DatabaseHealthDao().readDatabaseInfo();

        assertNotNull(info.serverVersion());
        assertFalse(info.serverVersion().isBlank());
    }

    @Test
    void queriesCategoriesThroughDao() throws Exception {
        Assumptions.assumeTrue(localDatabaseConfigured(),
                "NOT TESTED: enable integration tests, configure database.properties, and apply schema.sql/seed.sql first");
        DatabaseConfig.loadDefault();

        assertFalse(new CategoryDao().findActive().isEmpty());
    }
}
