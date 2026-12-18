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
import java.util.Optional;

/** JDBC persistence for category queries and lifecycle changes. */
public final class CategoryDao implements CategoryRepository {
    private static final String SELECT_COLUMNS = "SELECT id, name, description, image_path, is_active, created_at FROM categories ";

    @Override
    public List<Category> findAll() throws SQLException {
        return query(SELECT_COLUMNS + "ORDER BY name, id", null, null);
    }

    @Override
    public List<Category> findActive() throws SQLException {
        return query(SELECT_COLUMNS + "WHERE is_active = ? ORDER BY name, id", null, true);
    }

    @Override
    public Optional<Category> findById(long id) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(SELECT_COLUMNS + "WHERE id = ?")) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(map(resultSet)) : Optional.empty();
            }
        }
    }

    @Override
    public List<Category> search(String name, Boolean active) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT_COLUMNS).append("WHERE 1 = 1");
        List<Object> parameters = new ArrayList<>();
        if (name != null && !name.isBlank()) {
            sql.append(" AND name LIKE ?");
            parameters.add("%" + name + "%");
        }
        if (active != null) {
            sql.append(" AND is_active = ?");
            parameters.add(active);
        }
        sql.append(" ORDER BY name, id");
        return query(sql.toString(), parameters, null);
    }

    @Override
    public boolean nameExists(String name, Long exceptId) throws SQLException {
        String sql = "SELECT 1 FROM categories WHERE name = ?" + (exceptId == null ? "" : " AND id <> ?") + " LIMIT 1";
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, name);
            if (exceptId != null) statement.setLong(2, exceptId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    @Override
    public long create(String name, String description) throws SQLException {
        return create(name, description, null);
    }

    @Override
    public long create(String name, String description, String imagePath) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO categories(name, description, image_path) VALUES(?, ?, ?)",
                     java.sql.Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, name);
            statement.setString(2, description);
            statement.setString(3, imagePath);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("MySQL không trả về ID danh mục mới.");
                return keys.getLong(1);
            }
        }
    }

    @Override
    public boolean update(long id, String name, String description) throws SQLException {
        return update(id, name, description, null);
    }

    @Override
    public boolean update(long id, String name, String description, String imagePath) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE categories SET name = ?, description = ?, image_path = ? WHERE id = ?")) {
            statement.setString(1, name);
            statement.setString(2, description);
            statement.setString(3, imagePath);
            statement.setLong(4, id);
            if (statement.executeUpdate() > 0) return true;
        }
        return findById(id).isPresent();
    }

    @Override
    public boolean setActive(long id, boolean active) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE categories SET is_active = ? WHERE id = ?")) {
            statement.setBoolean(1, active);
            statement.setLong(2, id);
            if (statement.executeUpdate() > 0) return true;
        }
        return findById(id).isPresent();
    }

    @Override
    public boolean hasFoods(long id) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT 1 FROM foods WHERE category_id = ? LIMIT 1")) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    @Override
    public boolean hasAvailableFoods(long id) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT 1 FROM foods WHERE category_id = ? AND is_available = TRUE LIMIT 1")) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    /**
     * The category row is the serialization point for category deactivation and future food availability
     * changes. Food writes must lock this same category row first, in the same transaction, before they
     * create or move an available food into the category or change a food's availability.
     */
    @Override
    public CategoryDeactivationResult deactivateIfNoAvailableFoods(long id) throws SQLException {
        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try {
                if (!lockCategory(connection, id)) {
                    connection.commit();
                    return CategoryDeactivationResult.NOT_FOUND;
                }
                if (hasAvailableFoods(connection, id)) {
                    connection.commit();
                    return CategoryDeactivationResult.HAS_AVAILABLE_FOODS;
                }
                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE categories SET is_active = FALSE WHERE id = ?")) {
                    statement.setLong(1, id);
                    statement.executeUpdate();
                }
                connection.commit();
                return CategoryDeactivationResult.DEACTIVATED;
            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }
                throw exception;
            }
        }
    }

    private static boolean lockCategory(Connection connection, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id FROM categories WHERE id = ? FOR UPDATE")) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private static boolean hasAvailableFoods(Connection connection, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM foods WHERE category_id = ? AND is_available = TRUE LIMIT 1 FOR UPDATE")) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    @Override
    public boolean delete(long id) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM categories WHERE id = ?")) {
            statement.setLong(1, id);
            return statement.executeUpdate() > 0;
        }
    }

    private List<Category> query(String sql, List<Object> parameters, Boolean singleActiveParameter) throws SQLException {
        List<Category> categories = new ArrayList<>();
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (singleActiveParameter != null) statement.setBoolean(1, singleActiveParameter);
            if (parameters != null) {
                for (int i = 0; i < parameters.size(); i++) {
                    Object parameter = parameters.get(i);
                    if (parameter instanceof Boolean value) statement.setBoolean(i + 1, value);
                    else statement.setString(i + 1, (String) parameter);
                }
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) categories.add(map(resultSet));
            }
        }
        return List.copyOf(categories);
    }

    private static Category map(ResultSet resultSet) throws SQLException {
        Timestamp createdAt = resultSet.getTimestamp("created_at");
        return new Category(resultSet.getLong("id"), resultSet.getString("name"),
                resultSet.getString("description"), resultSet.getString("image_path"), resultSet.getBoolean("is_active"),
                createdAt == null ? null : createdAt.toLocalDateTime());
    }
}
