package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.model.Promotion;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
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
    public List<Promotion> findUsableNow() throws SQLException {
        return query(SELECT_COLUMNS + "WHERE is_active = TRUE AND starts_at <= CURRENT_TIMESTAMP "
                + "AND ends_at > CURRENT_TIMESTAMP ORDER BY name, id");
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
                     "SELECT 1 FROM promotions WHERE id = ? AND is_active = TRUE "
                             + "AND starts_at <= CURRENT_TIMESTAMP AND ends_at > CURRENT_TIMESTAMP LIMIT 1")) {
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
        Timestamp startsAt = resultSet.getTimestamp("starts_at");
        Timestamp endsAt = resultSet.getTimestamp("ends_at");
        return new Promotion(resultSet.getLong("id"), resultSet.getString("name"),
                resultSet.getBigDecimal("discount_percent"),
                startsAt == null ? null : startsAt.toLocalDateTime(),
                endsAt == null ? null : endsAt.toLocalDateTime(),
                resultSet.getBoolean("is_active"));
    }
}
