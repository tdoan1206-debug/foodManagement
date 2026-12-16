package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.model.RestaurantTable;
import com.foodmanagement.model.RestaurantTableStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** JDBC queries for table data and service status derived from OPEN orders. */
public final class RestaurantTableDao implements RestaurantTableRepository {
    private static final String OPEN_ORDER_COUNT = "COALESCE(open_orders.open_order_count, 0)";
    private static final String SELECT_FROM = "SELECT t.id, t.table_name, t.capacity, t.note, t.is_active, "
            + "t.created_at, " + OPEN_ORDER_COUNT + " AS open_order_count "
            + "FROM restaurant_tables t "
            + "LEFT JOIN (SELECT table_id, COUNT(*) AS open_order_count FROM orders "
            + "WHERE status = 'OPEN' GROUP BY table_id) open_orders ON open_orders.table_id = t.id ";
    private static final String STABLE_ORDER = " ORDER BY t.is_active DESC, t.table_name ASC, t.id ASC";

    @Override
    public List<RestaurantTable> findAll() throws SQLException {
        return query(SELECT_FROM + STABLE_ORDER, null);
    }

    @Override
    public Optional<RestaurantTable> findById(long id) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(SELECT_FROM + "WHERE t.id = ?")) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(map(resultSet)) : Optional.empty();
            }
        }
    }

    @Override
    public List<RestaurantTable> search(String name, RestaurantTableStatus status) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT_FROM).append("WHERE 1 = 1");
        String query = name == null ? null : name.strip();
        if (query != null && !query.isEmpty()) sql.append(" AND t.table_name LIKE ?");
        if (status != null) {
            switch (status) {
                case AVAILABLE -> sql.append(" AND t.is_active = TRUE AND ").append(OPEN_ORDER_COUNT).append(" = 0");
                case OCCUPIED -> sql.append(" AND t.is_active = TRUE AND ").append(OPEN_ORDER_COUNT).append(" > 0");
                case INACTIVE -> sql.append(" AND t.is_active = FALSE");
            }
        }
        sql.append(STABLE_ORDER);
        return query(sql.toString(), query == null || query.isEmpty() ? null : query);
    }

    @Override
    public boolean hasOpenOrder(long tableId) throws SQLException {
        return exists("SELECT 1 FROM orders WHERE table_id = ? AND status = 'OPEN' LIMIT 1", tableId);
    }

    @Override
    public boolean hasOrderHistory(long tableId) throws SQLException {
        return exists("SELECT 1 FROM orders WHERE table_id = ? LIMIT 1", tableId);
    }

    @Override
    public boolean nameExists(String name, Long exceptId) throws SQLException {
        String sql = "SELECT 1 FROM restaurant_tables WHERE table_name = ?"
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
    public List<RestaurantTable> findStatusInconsistencies() throws SQLException {
        return query(SELECT_FROM + "WHERE (t.is_active = FALSE AND " + OPEN_ORDER_COUNT + " > 0) OR ("
                + OPEN_ORDER_COUNT + " > 1)" + STABLE_ORDER,
                null);
    }

    @Override
    public long create(String name, int capacity, String note) throws SQLException {
        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO restaurant_tables(table_name, capacity, note, is_active) VALUES(?, ?, ?, TRUE)",
                    Statement.RETURN_GENERATED_KEYS)) {
                statement.setString(1, name);
                statement.setInt(2, capacity);
                statement.setString(3, note);
                statement.executeUpdate();
                long id;
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (!keys.next()) throw new SQLException("MySQL không trả về ID bàn mới.");
                    id = keys.getLong(1);
                }
                connection.commit();
                return id;
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    @Override
    public RestaurantTableUpdateResult updateDetails(long id, String name, int capacity, String note)
            throws SQLException {
        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try {
                Boolean active = lockTable(connection, id);
                if (active == null) {
                    connection.commit();
                    return RestaurantTableUpdateResult.NOT_FOUND;
                }
                if (!active && hasOpenOrder(connection, id)) {
                    connection.commit();
                    return RestaurantTableUpdateResult.INACTIVE_WITH_OPEN_ORDER;
                }
                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE restaurant_tables SET table_name = ?, capacity = ?, note = ? WHERE id = ?")) {
                    statement.setString(1, name);
                    statement.setInt(2, capacity);
                    statement.setString(3, note);
                    statement.setLong(4, id);
                    statement.executeUpdate();
                }
                connection.commit();
                return RestaurantTableUpdateResult.UPDATED;
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    @Override
    public RestaurantTableStateChangeResult deactivate(long id) throws SQLException {
        return changeActiveState(id, false);
    }

    @Override
    public RestaurantTableStateChangeResult activate(long id) throws SQLException {
        return changeActiveState(id, true);
    }

    private RestaurantTableStateChangeResult changeActiveState(long id, boolean active) throws SQLException {
        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try {
                Boolean currentlyActive = lockTable(connection, id);
                if (currentlyActive == null) {
                    connection.commit();
                    return RestaurantTableStateChangeResult.NOT_FOUND;
                }

                boolean hasOpenOrder = hasOpenOrder(connection, id);
                if (!currentlyActive && hasOpenOrder) {
                    connection.commit();
                    return RestaurantTableStateChangeResult.INACTIVE_WITH_OPEN_ORDER;
                }
                if (!active && hasOpenOrder) {
                    connection.commit();
                    return RestaurantTableStateChangeResult.HAS_OPEN_ORDER;
                }
                if (currentlyActive == active) {
                    connection.commit();
                    return RestaurantTableStateChangeResult.ALREADY_IN_STATE;
                }

                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE restaurant_tables SET is_active = ? WHERE id = ? AND is_active = ?")) {
                    statement.setBoolean(1, active);
                    statement.setLong(2, id);
                    statement.setBoolean(3, currentlyActive);
                    if (statement.executeUpdate() != 1) {
                        throw new SQLException("Trạng thái bàn đã thay đổi đồng thời. Vui lòng tải lại dữ liệu.");
                    }
                }
                connection.commit();
                return RestaurantTableStateChangeResult.CHANGED;
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    @Override
    public RestaurantTableDeleteResult deleteIfUnused(long id) throws SQLException {
        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try {
                Boolean active = lockTable(connection, id);
                if (active == null) {
                    connection.commit();
                    return RestaurantTableDeleteResult.NOT_FOUND;
                }
                if (hasOpenOrder(connection, id)) {
                    connection.commit();
                    return active ? RestaurantTableDeleteResult.HAS_OPEN_ORDER
                            : RestaurantTableDeleteResult.INACTIVE_WITH_OPEN_ORDER;
                }
                if (hasOrderHistory(connection, id)) {
                    connection.commit();
                    return RestaurantTableDeleteResult.HAS_ORDER_HISTORY;
                }

                int affected;
                try (PreparedStatement statement = connection.prepareStatement(
                        "DELETE FROM restaurant_tables WHERE id = ? "
                                + "AND NOT EXISTS (SELECT 1 FROM orders WHERE table_id = ?)")) {
                    statement.setLong(1, id);
                    statement.setLong(2, id);
                    affected = statement.executeUpdate();
                }
                if (affected == 0) {
                    if (hasOpenOrder(connection, id)) {
                        connection.commit();
                        return active ? RestaurantTableDeleteResult.HAS_OPEN_ORDER
                                : RestaurantTableDeleteResult.INACTIVE_WITH_OPEN_ORDER;
                    }
                    if (hasOrderHistory(connection, id)) {
                        connection.commit();
                        return RestaurantTableDeleteResult.HAS_ORDER_HISTORY;
                    }
                    connection.commit();
                    return RestaurantTableDeleteResult.NOT_FOUND;
                }
                connection.commit();
                return RestaurantTableDeleteResult.DELETED;
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    private static Boolean lockTable(Connection connection, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT is_active FROM restaurant_tables WHERE id = ? FOR UPDATE")) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getBoolean(1) : null;
            }
        }
    }

    private static boolean hasOpenOrder(Connection connection, long tableId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM orders WHERE table_id = ? AND status = 'OPEN' LIMIT 1 FOR UPDATE")) {
            statement.setLong(1, tableId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private static boolean hasOrderHistory(Connection connection, long tableId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM orders WHERE table_id = ? LIMIT 1 FOR UPDATE")) {
            statement.setLong(1, tableId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private static void rollback(Connection connection, Exception failure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
        }
    }

    private boolean exists(String sql, long tableId) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, tableId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private List<RestaurantTable> query(String sql, String name) throws SQLException {
        List<RestaurantTable> tables = new ArrayList<>();
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (name != null) statement.setString(1, "%" + name + "%");
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) tables.add(map(resultSet));
            }
        }
        return List.copyOf(tables);
    }

    static RestaurantTable map(ResultSet resultSet) throws SQLException {
        Timestamp createdAt = resultSet.getTimestamp("created_at");
        return new RestaurantTable(resultSet.getLong("id"), resultSet.getString("table_name"),
                resultSet.getInt("capacity"), resultSet.getString("note"), resultSet.getBoolean("is_active"),
                resultSet.getLong("open_order_count") > 0,
                createdAt == null ? null : createdAt.toLocalDateTime());
    }
}
