package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.model.Food;
import com.foodmanagement.model.Promotion;
import com.foodmanagement.model.SalesMenuSnapshot;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

/** JDBC persistence for food queries and lifecycle changes. */
public final class FoodDao implements FoodRepository {
    private static final String SELECT_COLUMNS = "SELECT id, category_id, promotion_id, name, description, price, "
            + "image_path, is_available, created_at FROM foods ";
    private static final String SELECT_AVAILABLE_COLUMNS = "SELECT f.id, f.category_id, f.promotion_id, f.name, "
            + "f.description, f.price, f.image_path, f.is_available, f.created_at FROM foods f ";

    @Override
    public List<Food> findAll() throws SQLException {
        return query(SELECT_COLUMNS + "ORDER BY name, id", null);
    }

    @Override
    public List<Food> findAvailable() throws SQLException {
        return query(SELECT_AVAILABLE_COLUMNS + "JOIN categories c ON c.id = f.category_id "
                + "WHERE f.is_available = TRUE AND c.is_active = TRUE ORDER BY f.name, f.id", null);
    }

    @Override
    public SalesMenuSnapshot findAvailableForSalesSnapshot() throws SQLException {
        String sql = "SELECT f.id, f.category_id, f.promotion_id, f.name, f.description, f.price, f.image_path, "
                + "f.is_available, f.created_at, p.id AS promotion_row_id, p.name AS promotion_name, "
                + "p.discount_percent AS promotion_discount_percent, p.starts_at AS promotion_starts_at, "
                + "p.ends_at AS promotion_ends_at, p.is_active AS promotion_active, "
                + "CURRENT_TIMESTAMP AS reference_time FROM foods f "
                + "JOIN categories c ON c.id = f.category_id LEFT JOIN promotions p ON p.id = f.promotion_id "
                + "WHERE f.is_available = TRUE AND c.is_active = TRUE ORDER BY f.name, f.id";
        List<SalesMenuSnapshot.Entry> entries = new ArrayList<>();
        java.time.LocalDateTime referenceTime = null;
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                if (referenceTime == null) {
                    referenceTime = localDateTime(resultSet.getTimestamp("reference_time"));
                }
                Food food = map(resultSet);
                Long linkedPromotionId = food.promotionId();
                long promotionValue = resultSet.getLong("promotion_row_id");
                Promotion promotion = resultSet.wasNull() ? null : new Promotion(promotionValue,
                        resultSet.getString("promotion_name"),
                        resultSet.getBigDecimal("promotion_discount_percent"),
                        localDateTime(resultSet.getTimestamp("promotion_starts_at")),
                        localDateTime(resultSet.getTimestamp("promotion_ends_at")),
                        resultSet.getBoolean("promotion_active"));
                entries.add(new SalesMenuSnapshot.Entry(food, linkedPromotionId, promotion));
            }
        }
        return new SalesMenuSnapshot(entries, referenceTime);
    }

    @Override
    public Optional<Food> findById(long id) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(SELECT_COLUMNS + "WHERE id = ?")) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(map(resultSet)) : Optional.empty();
            }
        }
    }

    @Override
    public List<Food> search(String name, Long categoryId, Boolean available) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT_COLUMNS).append("WHERE 1 = 1");
        List<Object> parameters = new ArrayList<>();
        if (name != null && !name.isBlank()) {
            sql.append(" AND name LIKE ?");
            parameters.add("%" + name + "%");
        }
        if (categoryId != null) {
            sql.append(" AND category_id = ?");
            parameters.add(categoryId);
        }
        if (available != null) {
            sql.append(" AND is_available = ?");
            parameters.add(available);
        }
        sql.append(" ORDER BY name, id");
        return query(sql.toString(), parameters);
    }

    @Override
    public boolean nameExists(String name, Long exceptId) throws SQLException {
        String sql = "SELECT 1 FROM foods WHERE name = ?" + (exceptId == null ? "" : " AND id <> ?") + " LIMIT 1";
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
    public Food create(String name, long categoryId, Long promotionId, BigDecimal price,
                       String description, String imagePath, boolean available) throws SQLException {
        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try {
                Map<Long, Boolean> categories = lockCategories(connection, List.of(categoryId));
                Boolean categoryActive = categories.get(categoryId);
                if (categoryActive == null) throw persistence(FoodPersistenceException.Reason.CATEGORY_NOT_FOUND);
                if (available && !categoryActive) throw persistence(FoodPersistenceException.Reason.CATEGORY_INACTIVE);

                long id;
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO foods(category_id, promotion_id, name, description, price, image_path, is_available) "
                                + "VALUES(?, ?, ?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
                    statement.setLong(1, categoryId);
                    if (promotionId == null) statement.setNull(2, java.sql.Types.BIGINT);
                    else statement.setLong(2, promotionId);
                    statement.setString(3, name);
                    statement.setString(4, description);
                    statement.setBigDecimal(5, price);
                    statement.setString(6, imagePath);
                    statement.setBoolean(7, available);
                    statement.executeUpdate();
                    try (ResultSet keys = statement.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("MySQL không trả về ID món ăn mới.");
                        id = keys.getLong(1);
                    }
                }
                Food created = selectFood(connection, id, false).orElseThrow(
                        () -> new SQLException("Không tìm thấy món ăn vừa tạo."));
                connection.commit();
                return created;
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    @Override
    public Food update(long id, String name, long categoryId, Long promotionId, BigDecimal price,
                       String description, String imagePath, boolean available) throws SQLException {
        try (Connection connection = DatabaseConnection.open()) {
            long expectedCategoryId = readCategoryId(connection, id).orElseThrow(
                    () -> persistence(FoodPersistenceException.Reason.FOOD_NOT_FOUND));
            connection.setAutoCommit(false);
            try {
                Map<Long, Boolean> lockedCategories = lockCategories(connection, List.of(expectedCategoryId, categoryId));
                if (lockedCategories.size() != new TreeSet<>(List.of(expectedCategoryId, categoryId)).size()
                        || lockedCategories.get(categoryId) == null) {
                    throw persistence(FoodPersistenceException.Reason.CATEGORY_NOT_FOUND);
                }
                Food current = selectFood(connection, id, true).orElseThrow(
                        () -> persistence(FoodPersistenceException.Reason.FOOD_NOT_FOUND));
                if (current.categoryId() != expectedCategoryId) {
                    throw persistence(FoodPersistenceException.Reason.FOOD_CHANGED);
                }
                boolean targetActive = lockedCategories.get(categoryId);
                boolean movedWhileSelling = current.available() && current.categoryId() != categoryId;
                if (!targetActive && (available || movedWhileSelling)) {
                    throw persistence(FoodPersistenceException.Reason.CATEGORY_INACTIVE);
                }

                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE foods SET category_id = ?, promotion_id = ?, name = ?, description = ?, "
                                + "price = ?, image_path = ?, is_available = ? WHERE id = ?")) {
                    statement.setLong(1, categoryId);
                    if (promotionId == null) statement.setNull(2, java.sql.Types.BIGINT);
                    else statement.setLong(2, promotionId);
                    statement.setString(3, name);
                    statement.setString(4, description);
                    statement.setBigDecimal(5, price);
                    statement.setString(6, imagePath);
                    statement.setBoolean(7, available);
                    statement.setLong(8, id);
                    statement.executeUpdate();
                }
                Food updated = selectFood(connection, id, false).orElseThrow(
                        () -> persistence(FoodPersistenceException.Reason.FOOD_NOT_FOUND));
                connection.commit();
                return updated;
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    @Override
    public Food setAvailable(long id, boolean available) throws SQLException {
        try (Connection connection = DatabaseConnection.open()) {
            long expectedCategoryId = readCategoryId(connection, id).orElseThrow(
                    () -> persistence(FoodPersistenceException.Reason.FOOD_NOT_FOUND));
            connection.setAutoCommit(false);
            try {
                Map<Long, Boolean> lockedCategories = lockCategories(connection, List.of(expectedCategoryId));
                if (!lockedCategories.containsKey(expectedCategoryId)) {
                    throw persistence(FoodPersistenceException.Reason.CATEGORY_NOT_FOUND);
                }
                Food current = selectFood(connection, id, true).orElseThrow(
                        () -> persistence(FoodPersistenceException.Reason.FOOD_NOT_FOUND));
                if (current.categoryId() != expectedCategoryId) {
                    throw persistence(FoodPersistenceException.Reason.FOOD_CHANGED);
                }
                if (available && !lockedCategories.get(expectedCategoryId)) {
                    throw persistence(FoodPersistenceException.Reason.CATEGORY_INACTIVE);
                }
                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE foods SET is_available = ? WHERE id = ?")) {
                    statement.setBoolean(1, available);
                    statement.setLong(2, id);
                    statement.executeUpdate();
                }
                Food updated = selectFood(connection, id, false).orElseThrow(
                        () -> persistence(FoodPersistenceException.Reason.FOOD_NOT_FOUND));
                connection.commit();
                return updated;
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    @Override
    public boolean hasOrderDetails(long id) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT 1 FROM order_details WHERE food_id = ? LIMIT 1")) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    @Override
    public void delete(long id) throws SQLException {
        try (Connection connection = DatabaseConnection.open()) {
            long expectedCategoryId = readCategoryId(connection, id).orElseThrow(
                    () -> persistence(FoodPersistenceException.Reason.FOOD_NOT_FOUND));
            connection.setAutoCommit(false);
            try {
                Map<Long, Boolean> lockedCategories = lockCategories(connection, List.of(expectedCategoryId));
                if (!lockedCategories.containsKey(expectedCategoryId)) {
                    throw persistence(FoodPersistenceException.Reason.CATEGORY_NOT_FOUND);
                }
                Food current = selectFood(connection, id, true).orElseThrow(
                        () -> persistence(FoodPersistenceException.Reason.FOOD_NOT_FOUND));
                if (current.categoryId() != expectedCategoryId) {
                    throw persistence(FoodPersistenceException.Reason.FOOD_CHANGED);
                }
                if (hasOrderDetails(connection, id)) {
                    throw persistence(FoodPersistenceException.Reason.ORDER_REFERENCED);
                }
                try (PreparedStatement statement = connection.prepareStatement("DELETE FROM foods WHERE id = ?")) {
                    statement.setLong(1, id);
                    if (statement.executeUpdate() == 0) {
                        throw persistence(FoodPersistenceException.Reason.FOOD_NOT_FOUND);
                    }
                }
                connection.commit();
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    private List<Food> query(String sql, List<Object> parameters) throws SQLException {
        List<Food> foods = new ArrayList<>();
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (parameters != null) {
                for (int i = 0; i < parameters.size(); i++) {
                    Object parameter = parameters.get(i);
                    if (parameter instanceof Long value) statement.setLong(i + 1, value);
                    else if (parameter instanceof Boolean value) statement.setBoolean(i + 1, value);
                    else statement.setString(i + 1, (String) parameter);
                }
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) foods.add(map(resultSet));
            }
        }
        return List.copyOf(foods);
    }

    private static Optional<Long> readCategoryId(Connection connection, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT category_id FROM foods WHERE id = ?")) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(resultSet.getLong(1)) : Optional.empty();
            }
        }
    }

    private static Map<Long, Boolean> lockCategories(Connection connection, List<Long> ids) throws SQLException {
        java.util.LinkedHashMap<Long, Boolean> locked = new java.util.LinkedHashMap<>();
        for (long id : new TreeSet<>(ids)) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT is_active FROM categories WHERE id = ? FOR UPDATE")) {
                statement.setLong(1, id);
                try (ResultSet resultSet = statement.executeQuery()) {
                    if (resultSet.next()) locked.put(id, resultSet.getBoolean(1));
                }
            }
        }
        return Map.copyOf(locked);
    }

    private static Optional<Food> selectFood(Connection connection, long id, boolean forUpdate) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                SELECT_COLUMNS + "WHERE id = ?" + (forUpdate ? " FOR UPDATE" : ""))) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(map(resultSet)) : Optional.empty();
            }
        }
    }

    private static boolean hasOrderDetails(Connection connection, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM order_details WHERE food_id = ? LIMIT 1 FOR UPDATE")) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private static Food map(ResultSet resultSet) throws SQLException {
        Timestamp createdAt = resultSet.getTimestamp("created_at");
        long promotionValue = resultSet.getLong("promotion_id");
        Long promotionId = resultSet.wasNull() ? null : promotionValue;
        return new Food(resultSet.getLong("id"), resultSet.getLong("category_id"), promotionId,
                resultSet.getString("name"), resultSet.getString("description"), resultSet.getBigDecimal("price"),
                resultSet.getString("image_path"), resultSet.getBoolean("is_available"),
                createdAt == null ? null : createdAt.toLocalDateTime());
    }

    private static java.time.LocalDateTime localDateTime(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }

    private static FoodPersistenceException persistence(FoodPersistenceException.Reason reason) {
        return new FoodPersistenceException(reason);
    }

    private static void rollback(Connection connection, Throwable original) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            original.addSuppressed(rollbackFailure);
        }
    }
}
