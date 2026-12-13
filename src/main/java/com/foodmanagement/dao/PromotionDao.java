package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.model.Promotion;
import com.foodmanagement.model.PromotionCatalogSnapshot;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Read-only JDBC access to promotions; this DAO does not manage their lifecycle. */
public final class PromotionDao implements PromotionRepository {
    private static final String SELECT_COLUMNS = "SELECT id, name, discount_percent, starts_at, ends_at, is_active "
            + "FROM promotions ";

    @Override
    public List<Promotion> findAll() throws SQLException {
        return query(SELECT_COLUMNS + "ORDER BY name, id");
    }

    @Override
    public PromotionCatalogSnapshot findAllSnapshot() throws SQLException {
        String sql = "SELECT id, name, discount_percent, starts_at, ends_at, is_active, "
                + "CURRENT_TIMESTAMP AS reference_time FROM promotions ORDER BY name, id";
        List<Promotion> promotions = new ArrayList<>();
        LocalDateTime referenceTime = null;
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                if (referenceTime == null) referenceTime = localDateTime(resultSet.getTimestamp("reference_time"));
                promotions.add(map(resultSet));
            }
        }
        if (referenceTime == null) {
            try (Connection connection = DatabaseConnection.open();
                 PreparedStatement statement = connection.prepareStatement("SELECT CURRENT_TIMESTAMP");
                 ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) referenceTime = localDateTime(resultSet.getTimestamp(1));
            }
        }
        return new PromotionCatalogSnapshot(promotions, referenceTime);
    }

    @Override
    public List<Promotion> findUsableNow() throws SQLException {
        PromotionCatalogSnapshot snapshot = findAllSnapshot();
        return snapshot.promotions().stream().filter(promotion -> promotion.isUsableAt(snapshot.referenceTime()))
                .toList();
    }

    @Override
    public Optional<Promotion> findById(long id) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(SELECT_COLUMNS + "WHERE id = ?")) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(map(resultSet)) : Optional.empty();
            }
        }
    }

    @Override
    public boolean isUsableNow(long id) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT id, name, discount_percent, starts_at, ends_at, is_active, "
                             + "CURRENT_TIMESTAMP AS reference_time FROM promotions WHERE id = ?")) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() && map(resultSet).isUsableAt(
                        localDateTime(resultSet.getTimestamp("reference_time")));
            }
        }
    }

    @Override
    public boolean nameExists(String name, Long exceptId) throws SQLException {
        String sql = "SELECT 1 FROM promotions WHERE name = ?"
                + (exceptId == null ? "" : " AND id <> ?") + " LIMIT 1";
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
    public long create(String name, java.math.BigDecimal discountPercent, LocalDateTime startsAt,
                       LocalDateTime endsAt, boolean active) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO promotions(name, discount_percent, starts_at, ends_at, is_active) "
                             + "VALUES(?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, name);
            statement.setBigDecimal(2, discountPercent);
            statement.setObject(3, startsAt);
            statement.setObject(4, endsAt);
            statement.setBoolean(5, active);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("MySQL không trả về ID khuyến mại mới.");
                return keys.getLong(1);
            }
        }
    }

    @Override
    public boolean update(long id, String name, java.math.BigDecimal discountPercent, LocalDateTime startsAt,
                          LocalDateTime endsAt, boolean active) throws SQLException {
        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try {
                if (!lockPromotion(connection, id)) {
                    connection.commit();
                    return false;
                }
                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE promotions SET name = ?, discount_percent = ?, starts_at = ?, ends_at = ?, "
                                + "is_active = ? WHERE id = ?")) {
                    statement.setString(1, name);
                    statement.setBigDecimal(2, discountPercent);
                    statement.setObject(3, startsAt);
                    statement.setObject(4, endsAt);
                    statement.setBoolean(5, active);
                    statement.setLong(6, id);
                    statement.executeUpdate();
                }
                connection.commit();
                return true;
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    @Override
    public boolean setActive(long id, boolean active) throws SQLException {
        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try {
                if (!lockPromotion(connection, id)) {
                    connection.commit();
                    return false;
                }
                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE promotions SET is_active = ? WHERE id = ?")) {
                    statement.setBoolean(1, active);
                    statement.setLong(2, id);
                    statement.executeUpdate();
                }
                connection.commit();
                return true;
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    @Override
    public boolean hasFoods(long id) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT 1 FROM foods WHERE promotion_id = ? LIMIT 1")) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    @Override
    public PromotionDeleteResult deleteIfUnreferenced(long id) throws SQLException {
        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try {
                if (!lockPromotion(connection, id)) {
                    connection.commit();
                    return PromotionDeleteResult.NOT_FOUND;
                }
                if (hasFoodsForUpdate(connection, id)) {
                    connection.commit();
                    return PromotionDeleteResult.REFERENCED;
                }
                try (PreparedStatement statement = connection.prepareStatement(
                        "DELETE FROM promotions WHERE id = ?")) {
                    statement.setLong(1, id);
                    if (statement.executeUpdate() == 0) {
                        connection.commit();
                        return PromotionDeleteResult.NOT_FOUND;
                    }
                }
                connection.commit();
                return PromotionDeleteResult.DELETED;
            } catch (SQLException exception) {
                rollback(connection, exception);
                if (hasError(exception, 1451)) return PromotionDeleteResult.REFERENCED;
                throw exception;
            } catch (RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    private static boolean lockPromotion(Connection connection, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id FROM promotions WHERE id = ? FOR UPDATE")) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private static boolean hasFoodsForUpdate(Connection connection, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM foods WHERE promotion_id = ? LIMIT 1 FOR UPDATE")) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private static List<Promotion> query(String sql) throws SQLException {
        List<Promotion> promotions = new ArrayList<>();
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) promotions.add(map(resultSet));
        }
        return List.copyOf(promotions);
    }

    private static Promotion map(ResultSet resultSet) throws SQLException {
        return new Promotion(resultSet.getLong("id"), resultSet.getString("name"),
                resultSet.getBigDecimal("discount_percent"),
                resultSet.getObject("starts_at", LocalDateTime.class),
                resultSet.getObject("ends_at", LocalDateTime.class),
                resultSet.getBoolean("is_active"));
    }

    private static LocalDateTime localDateTime(java.sql.Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }

    private static void rollback(Connection connection, Throwable original) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            original.addSuppressed(rollbackFailure);
        }
    }

    private static boolean hasError(SQLException exception, int errorCode) {
        for (SQLException current = exception; current != null; current = current.getNextException()) {
            if (current.getErrorCode() == errorCode) return true;
            for (Throwable cause = current.getCause(); cause != null; cause = cause.getCause()) {
                if (cause instanceof SQLException nested && nested.getErrorCode() == errorCode) return true;
            }
        }
        return false;
    }
}
