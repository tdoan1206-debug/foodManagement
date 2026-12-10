package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.model.Category;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/** Read-only category query for verifying JDBC-to-DAO data mapping. */
public final class CategoryDao {
    public List<Category> findActive() throws SQLException {
        String sql = "SELECT id, name, description, is_active, created_at "
                + "FROM categories WHERE is_active = ? ORDER BY name";
        List<Category> categories = new ArrayList<>();
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setBoolean(1, true);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    Timestamp createdAt = resultSet.getTimestamp("created_at");
                    categories.add(new Category(
                            resultSet.getLong("id"),
                            resultSet.getString("name"),
                            resultSet.getString("description"),
                            resultSet.getBoolean("is_active"),
                            createdAt == null ? null : createdAt.toLocalDateTime()));
                }
            }
        }
        return List.copyOf(categories);
    }
}
