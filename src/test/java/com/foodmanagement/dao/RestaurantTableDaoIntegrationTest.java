package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.model.RestaurantTable;
import com.foodmanagement.model.RestaurantTableStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RestaurantTableDaoIntegrationTest {
    private final RestaurantTableDao tables = new RestaurantTableDao();
    private final List<Long> tableIds = new ArrayList<>();
    private final List<Long> orderIds = new ArrayList<>();
    private String marker;
    private long availableId;
    private long occupiedId;
    private long inactiveId;
    private long historyId;
    private long inactiveOpenId;
    private String availableName;
    private String markerName;

    @BeforeEach
    void createIsolatedFixture() throws Exception {
        Assumptions.assumeTrue(Boolean.getBoolean("foodmanagement.integrationTest")
                        && com.foodmanagement.config.TestDatabaseSettings.isConfigured(),
                "NOT TESTED: enable integration tests and configure local database.properties");
        marker = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        markerName = "testday5_" + marker;
        availableName = markerName + "_available";

        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try {
                long createdBy = findExistingUserId(connection);
                availableId = insertTable(connection, availableName, true);
                occupiedId = insertTable(connection, markerName + "_occupied", true);
                inactiveId = insertTable(connection, markerName + "_inactive", false);
                historyId = insertTable(connection, markerName + "_history", true);
                inactiveOpenId = insertTable(connection, markerName + "_inactive_open", false);

                orderIds.add(insertOrder(connection, occupiedId, createdBy, "OPEN"));
                long paidOrderId = insertOrder(connection, historyId, createdBy, "PAID");
                orderIds.add(paidOrderId);
                insertInvoice(connection, paidOrderId, createdBy, "testday5-" + marker + "-paid");
                orderIds.add(insertOrder(connection, historyId, createdBy, "CANCELLED"));
                orderIds.add(insertOrder(connection, inactiveOpenId, createdBy, "OPEN"));
                connection.commit();
            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    exception.addSuppressed(rollbackFailure);
                }
                throw exception;
            }
        }
    }

    @AfterEach
    void removeOnlyFixtureRows() throws SQLException {
        if (tableIds.isEmpty() && orderIds.isEmpty()) return;
        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try {
                for (long orderId : orderIds) {
                    delete(connection, "DELETE FROM invoices WHERE order_id = ?", orderId);
                    delete(connection, "DELETE FROM orders WHERE id = ?", orderId);
                }
                for (long tableId : tableIds) delete(connection, "DELETE FROM restaurant_tables WHERE id = ?", tableId);
                connection.commit();
            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    exception.addSuppressed(rollbackFailure);
                }
                throw exception;
            }
        }
    }

    @Test
    void listsAllTablesAndFiltersTheThreeDerivedServiceStates() throws Exception {
        List<RestaurantTable> all = tables.findAll();
        List<Long> allIds = all.stream().map(RestaurantTable::id).toList();
        assertEquals(allIds, tables.findAll().stream().map(RestaurantTable::id).toList(),
                "Repeated reads should preserve a stable order");
        int firstInactiveIndex = all.indexOf(all.stream().filter(table -> !table.active()).findFirst().orElse(null));
        if (firstInactiveIndex >= 0) {
            assertTrue(all.subList(firstInactiveIndex, all.size()).stream().noneMatch(RestaurantTable::active),
                    "Active tables should precede inactive tables");
        }

        RestaurantTable available = findFixture(all, availableId);
        RestaurantTable occupied = findFixture(all, occupiedId);
        RestaurantTable inactive = findFixture(all, inactiveId);
        RestaurantTable history = findFixture(all, historyId);
        RestaurantTable inactiveWithOpenOrder = findFixture(all, inactiveOpenId);
        assertEquals(RestaurantTableStatus.AVAILABLE, available.serviceStatus());
        assertEquals(RestaurantTableStatus.OCCUPIED, occupied.serviceStatus());
        assertEquals(RestaurantTableStatus.INACTIVE, inactive.serviceStatus());
        assertEquals(RestaurantTableStatus.AVAILABLE, history.serviceStatus(),
                "PAID and CANCELLED orders must not count as serving");
        assertEquals(RestaurantTableStatus.INACTIVE, inactiveWithOpenOrder.serviceStatus());
        assertTrue(inactiveWithOpenOrder.hasInactiveOpenOrder());

        assertTrue(tables.search(markerName, RestaurantTableStatus.AVAILABLE).stream()
                .anyMatch(table -> table.id() == availableId));
        assertTrue(tables.search(markerName, RestaurantTableStatus.AVAILABLE).stream()
                .anyMatch(table -> table.id() == historyId));
        assertTrue(tables.search(markerName, RestaurantTableStatus.OCCUPIED).stream()
                .anyMatch(table -> table.id() == occupiedId));
        List<RestaurantTable> inactiveRows = tables.search(markerName, RestaurantTableStatus.INACTIVE);
        assertTrue(inactiveRows.stream().anyMatch(table -> table.id() == inactiveId));
        assertTrue(inactiveRows.stream().anyMatch(table -> table.id() == inactiveOpenId));
        assertEquals(5, tables.search(markerName, null).size());
    }

    @Test
    void findsTablesByIdAndNameAndChecksOrderAndDuplicateNameFacts() throws Exception {
        assertEquals(availableId, tables.findById(availableId).orElseThrow().id());
        assertTrue(tables.findById(Long.MAX_VALUE).isEmpty());
        assertEquals(availableId, tables.search(availableName, null).getFirst().id());
        assertTrue(tables.hasOpenOrder(occupiedId));
        assertFalse(tables.hasOpenOrder(availableId));
        assertFalse(tables.hasOpenOrder(historyId), "PAID and CANCELLED orders are not OPEN");
        assertTrue(tables.hasOpenOrder(inactiveOpenId));
        assertFalse(tables.hasOrderHistory(availableId));
        assertTrue(tables.hasOrderHistory(historyId));
        assertTrue(tables.nameExists(availableName, null));
        assertTrue(tables.nameExists(availableName.toUpperCase(java.util.Locale.ROOT), null),
                "Name lookup should follow the schema's case-insensitive collation");
        assertFalse(tables.nameExists(availableName, availableId));
    }

    @Test
    void reportsInactiveTablesThatStillHaveOpenOrders() throws Exception {
        List<RestaurantTable> inconsistent = tables.findStatusInconsistencies();
        RestaurantTable fixture = findFixture(inconsistent, inactiveOpenId);

        assertTrue(fixture.hasOpenOrder());
        assertTrue(fixture.hasInactiveOpenOrder());
        assertEquals(RestaurantTableStatus.INACTIVE, fixture.serviceStatus());
        assertFalse(tables.search(markerName, RestaurantTableStatus.OCCUPIED).stream()
                .anyMatch(table -> table.id() == inactiveOpenId));
    }

    private static RestaurantTable findFixture(List<RestaurantTable> rows, long id) {
        return rows.stream().filter(table -> table.id() == id).findFirst().orElseThrow();
    }

    private long findExistingUserId(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT id FROM users ORDER BY id LIMIT 1");
             ResultSet resultSet = statement.executeQuery()) {
            if (!resultSet.next()) throw new SQLException("Restaurant table integration test requires one user row.");
            return resultSet.getLong(1);
        }
    }

    private long insertTable(Connection connection, String name, boolean active) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO restaurant_tables(table_name, capacity, is_active) VALUES(?, 4, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, name);
            statement.setBoolean(2, active);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("MySQL did not return the fixture table ID.");
                long id = keys.getLong(1);
                tableIds.add(id);
                return id;
            }
        }
    }

    private long insertOrder(Connection connection, long tableId, long createdBy, String status) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO orders(table_id, created_by, status, opened_at, closed_at) "
                        + "VALUES(?, ?, ?, CURRENT_TIMESTAMP, ?)", Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, tableId);
            statement.setLong(2, createdBy);
            statement.setString(3, status);
            if ("OPEN".equals(status)) statement.setNull(4, Types.TIMESTAMP);
            else statement.setTimestamp(4, Timestamp.from(java.time.Instant.now()));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("MySQL did not return the fixture order ID.");
                return keys.getLong(1);
            }
        }
    }

    private void insertInvoice(Connection connection, long orderId, long settledBy, String invoiceNumber)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO invoices(invoice_number, order_id, settled_by, subtotal, discount_amount, total_amount, "
                        + "amount_received, change_amount, payment_method) VALUES(?, ?, ?, 100.00, 0.00, "
                        + "100.00, 100.00, 0.00, 'CASH')")) {
            statement.setString(1, invoiceNumber);
            statement.setLong(2, orderId);
            statement.setLong(3, settledBy);
            statement.executeUpdate();
        }
    }

    private static void delete(Connection connection, String sql, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.executeUpdate();
        }
    }
}
