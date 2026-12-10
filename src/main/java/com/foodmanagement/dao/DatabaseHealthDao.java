package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** Small read-only DAO used to verify a real database session. */
public final class DatabaseHealthDao {
    public DatabaseInfo readDatabaseInfo() throws SQLException {
        String sql = "SELECT DATABASE(), VERSION()";
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            resultSet.next();
            return new DatabaseInfo(resultSet.getString(1), resultSet.getString(2));
        }
    }

    public record DatabaseInfo(String databaseName, String serverVersion) {
    }
}
