package com.foodmanagement.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** Opens short-lived JDBC connections; callers own and close the returned connection. */
public final class DatabaseConnection {
    private DatabaseConnection() {
    }

    public static Connection open() throws SQLException {
        DatabaseConfig config = DatabaseConfig.loadDefault();
        try {
            return DriverManager.getConnection(config.url(), config.username(), config.password());
        } catch (SQLException exception) {
            throw new SQLException("Cannot connect to MySQL. Check that MySQL Server is running and that "
                    + "database.properties has the correct local URL and account.",
                    exception.getSQLState(), exception.getErrorCode(), exception);
        }
    }
}
