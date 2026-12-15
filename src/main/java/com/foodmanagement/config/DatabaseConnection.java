package com.foodmanagement.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.ResultSet;
import java.sql.Statement;

/** Opens short-lived JDBC connections; callers own and close the returned connection. */
public final class DatabaseConnection {
    private DatabaseConnection() {
    }

    public static Connection open() throws SQLException {
        boolean integrationTest = Boolean.getBoolean("foodmanagement.integrationTest");
        DatabaseConfig config = integrationTest
                ? DatabaseConfig.load(java.nio.file.Path.of(System.getProperty(
                        "foodmanagement.testConfig", "database-test.properties")))
                : DatabaseConfig.loadDefault();
        if (integrationTest) requireTestUrl(config.url());
        try {
            Connection connection = DriverManager.getConnection(config.url(), config.username(), config.password());
            if (integrationTest) {
                try {
                    requireTestDatabase(connection);
                } catch (SQLException | RuntimeException failure) {
                    try { connection.close(); } catch (SQLException closeFailure) { failure.addSuppressed(closeFailure); }
                    throw failure;
                }
            }
            return connection;
        } catch (SQLException exception) {
            if (exception instanceof UnsafeTestDatabaseException) throw exception;
            throw new SQLException("Cannot connect to MySQL. Check that MySQL Server is running and that "
                    + "the selected local database configuration has the correct URL and account.",
                    exception.getSQLState(), exception.getErrorCode(), exception);
        }
    }

    static void requireTestUrl(String url) throws UnsafeTestDatabaseException {
        if (url == null || !url.matches("jdbc:mysql://[^/?#]+/food_management_test(?:\\?[^#]*)?")) {
            throw new UnsafeTestDatabaseException("Integration tests require a JDBC URL for food_management_test.");
        }
    }

    static void requireTestDatabase(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT DATABASE(), CURRENT_USER()")) {
            if (!result.next() || !"food_management_test".equals(result.getString(1))) {
                throw new UnsafeTestDatabaseException("Integration tests require the actual database food_management_test.");
            }
            String account = result.getString(2);
            if (account == null || account.regionMatches(true, 0, "root@", 0, 5)) {
                throw new UnsafeTestDatabaseException("Integration tests cannot use the root account.");
            }
        }
    }

    static final class UnsafeTestDatabaseException extends SQLException {
        UnsafeTestDatabaseException(String message) { super(message); }
    }
}
