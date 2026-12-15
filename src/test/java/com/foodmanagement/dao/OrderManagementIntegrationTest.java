package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.model.FoodOrder;
import com.foodmanagement.model.OrderStatus;
import com.foodmanagement.model.RestaurantTable;
import com.foodmanagement.model.RestaurantTableStatus;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.service.AuthenticationService;
import com.foodmanagement.service.BusinessException;
import com.foodmanagement.service.OrderService;
import com.foodmanagement.service.RestaurantTableService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.math.BigDecimal;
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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class OrderManagementIntegrationTest {
    private final RestaurantTableDao tables = new RestaurantTableDao();
    private final OrderDao orders = new OrderDao();
    private final UserAccountDao accounts = new UserAccountDao();
    private String fixturePrefix;
    private AuditSnapshot baseline;
    private SessionManager adminSessions;
    private OrderService adminOrders;
    private RestaurantTableService adminTables;

    @BeforeEach
    void loginAndPrepareFixturePrefix() throws Exception {
        Assumptions.assumeTrue(Boolean.getBoolean("foodmanagement.integrationTest")
                        && com.foodmanagement.config.TestDatabaseSettings.isConfigured(),
                "NOT TESTED: enable integration tests and configure local database.properties");
        baseline = readAuditSnapshot();
        fixturePrefix = "testday6order_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12) + "_";
        adminSessions = new SessionManager();
        new AuthenticationService(accounts, adminSessions, new PasswordHasher()).login("admin", "Demo@123");
        adminOrders = new OrderService(orders, accounts, adminSessions);
        adminTables = new RestaurantTableService(tables, accounts, adminSessions);
    }

    @AfterEach
    void removeOnlyRowsUnderThisFixturePrefix() throws SQLException {
        if (fixturePrefix == null) return;
        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try {
                for (long tableId : findFixtureTableIds(connection)) {
                    List<Long> orderIds = new ArrayList<>();
                    try (PreparedStatement statement = connection.prepareStatement(
                            "SELECT id FROM orders WHERE table_id = ?")) {
                        statement.setLong(1, tableId);
                        try (ResultSet result = statement.executeQuery()) {
                            while (result.next()) orderIds.add(result.getLong(1));
                        }
                    }
                    for (long orderId : orderIds) {
                        deleteById(connection, "DELETE FROM invoices WHERE order_id = ?", orderId);
                        deleteById(connection, "DELETE FROM order_details WHERE order_id = ?", orderId);
                        deleteById(connection, "DELETE FROM orders WHERE id = ?", orderId);
                    }
                    deleteById(connection, "DELETE FROM restaurant_tables WHERE id = ?", tableId);
                }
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
        assertEquals(baseline, readAuditSnapshot(), "Order fixture cleanup must preserve live counts and money totals");
    }

    @Test
    void createsAndReopensOneOrderAndDerivesTableOccupancy() throws Exception {
        RestaurantTable table = createTable("reopen");

        FoodOrder created = adminOrders.openOrCreateForTable(table.id());
        assertEquals(OrderStatus.OPEN, created.status());
        assertEquals(adminSessions.requireSession().accountId(), created.createdBy());
        assertNotNull(created.openedAt());
        assertNull(created.closedAt());
        assertTrue(orders.hasOpenOrder(table.id()));
        assertEquals(RestaurantTableStatus.OCCUPIED,
                adminTables.findById(table.id()).orElseThrow().serviceStatus());

        SessionManager staffSessions = loginStaff();
        FoodOrder reopened = orderService(staffSessions).openOrCreateForTable(table.id());
        assertEquals(created.id(), reopened.id());
        assertEquals(created.createdBy(), reopened.createdBy());
        assertEquals(created.openedAt(), reopened.openedAt());
        assertEquals(1, countOpenOrders(table.id()));
        assertEquals(0, countInvoices(created.id()), "Opening an order must not create an invoice");
    }

    @Test
    void refusesInactiveTablesAndPreservesPaidAndCancelledHistory() throws Exception {
        RestaurantTable inactive = createTable("inactive");
        adminTables.deactivate(inactive.id());
        assertThrows(BusinessException.class, () -> adminOrders.openOrCreateForTable(inactive.id()));
        assertFalse(orders.hasOpenOrder(inactive.id()));

        RestaurantTable historyTable = createTable("history");
        long paidId = insertClosedOrder(historyTable.id(), "PAID");
        long cancelledId = insertClosedOrder(historyTable.id(), "CANCELLED");
        assertFalse(orders.hasOpenOrder(historyTable.id()));

        FoodOrder current = adminOrders.openOrCreateForTable(historyTable.id());
        assertNotEquals(paidId, current.id());
        assertNotEquals(cancelledId, current.id());
        assertEquals(OrderStatus.PAID, orders.findById(paidId).orElseThrow().status());
        assertEquals(OrderStatus.CANCELLED, orders.findById(cancelledId).orElseThrow().status());
        assertEquals(2, countClosedOrders(historyTable.id()));
        assertEquals(1, countOpenOrders(historyTable.id()));

        assertThrows(BusinessException.class, () -> adminTables.deactivate(historyTable.id()));
        assertThrows(BusinessException.class, () -> adminTables.delete(historyTable.id()));
        assertEquals(RestaurantTableStatus.OCCUPIED,
                adminTables.findById(historyTable.id()).orElseThrow().serviceStatus());
    }

    @Test
    void twoIndependentSessionsOpeningOneTableReuseTheSameOrder() throws Exception {
        RestaurantTable table = createTable("concurrent");
        SessionManager staffSessions = loginStaff();
        OrderService staffOrders = orderService(staffSessions);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<FoodOrder> adminFuture = executor.submit(() -> {
                if (!start.await(5, TimeUnit.SECONDS)) throw new SQLException("Timed out waiting to start.");
                return adminOrders.openOrCreateForTable(table.id());
            });
            Future<FoodOrder> staffFuture = executor.submit(() -> {
                if (!start.await(5, TimeUnit.SECONDS)) throw new SQLException("Timed out waiting to start.");
                return staffOrders.openOrCreateForTable(table.id());
            });
            start.countDown();
            FoodOrder adminResult = adminFuture.get(12, TimeUnit.SECONDS);
            FoodOrder staffResult = staffFuture.get(12, TimeUnit.SECONDS);
            assertEquals(adminResult.id(), staffResult.id());
            assertEquals(1, countOpenOrders(table.id()));
        } finally {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS), "Order workers must terminate promptly");
        }
    }

    @Test
    void openingSerializesWithTableDeactivation() throws Exception {
        RestaurantTable table = createTable("deactivation-race");
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> openFuture = executor.submit(() -> {
                if (!start.await(5, TimeUnit.SECONDS)) throw new SQLException("Timed out waiting to start.");
                try {
                    adminOrders.openOrCreateForTable(table.id());
                    return true;
                } catch (BusinessException expectedRaceOutcome) {
                    return false;
                }
            });
            Future<Boolean> deactivateFuture = executor.submit(() -> {
                if (!start.await(5, TimeUnit.SECONDS)) throw new SQLException("Timed out waiting to start.");
                try {
                    adminTables.deactivate(table.id());
                    return true;
                } catch (BusinessException expectedRaceOutcome) {
                    return false;
                }
            });
            start.countDown();
            boolean opened = openFuture.get(12, TimeUnit.SECONDS);
            boolean deactivated = deactivateFuture.get(12, TimeUnit.SECONDS);
            assertNotEquals(opened, deactivated,
                    "Either opening wins and deactivation is blocked, or deactivation wins and opening is blocked");

            RestaurantTable afterRace = tables.findById(table.id()).orElseThrow();
            assertFalse(afterRace.hasInactiveOpenOrder(), "A committed state must not have an inactive OPEN table");
            assertEquals(opened, afterRace.hasOpenOrder());
            assertEquals(deactivated, !afterRace.active());
        } finally {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS), "Order workers must terminate promptly");
        }
    }

    @Test
    void failedInsertRollsBackWithoutLeavingAnOpenOrder() throws Exception {
        RestaurantTable table = createTable("rollback");

        assertThrows(SQLException.class,
                () -> orders.openOrCreateForTable(table.id(), Long.MAX_VALUE));

        assertFalse(orders.hasOpenOrder(table.id()));
        assertEquals(RestaurantTableStatus.AVAILABLE,
                adminTables.findById(table.id()).orElseThrow().serviceStatus());
    }

    @Test
    void readOnlyAuditConfirmsOrderBaselineAndNoOrderFixturesRemain() throws Exception {
        assertEquals(baseline, readAuditSnapshot(), "Read-only audit must match the dynamic pre-test baseline");
        assertEquals(0, countTablesWithPrefix(fixturePrefix), "This test did not create any table fixtures");
    }

    private AuditSnapshot readAuditSnapshot() throws SQLException {
        String sql = "SELECT (SELECT COUNT(*) FROM restaurant_tables), (SELECT COUNT(*) FROM categories), "
                + "(SELECT COUNT(*) FROM foods), (SELECT COUNT(*) FROM promotions), "
                + "(SELECT COUNT(*) FROM orders WHERE status = 'OPEN'), "
                + "(SELECT COUNT(*) FROM orders WHERE status = 'PAID'), "
                + "(SELECT COUNT(*) FROM orders WHERE status = 'CANCELLED'), "
                + "(SELECT COUNT(*) FROM order_details), (SELECT COUNT(*) FROM invoices), "
                + "(SELECT COALESCE(SUM(unit_price * quantity), 0) FROM order_details), "
                + "(SELECT COALESCE(SUM(d.unit_price * d.quantity), 0) FROM order_details d "
                + "JOIN orders o ON o.id = d.order_id WHERE o.status = 'OPEN'), "
                + "(SELECT COALESCE(SUM(subtotal), 0) FROM invoices), "
                + "(SELECT COALESCE(SUM(discount_amount), 0) FROM invoices), "
                + "(SELECT COALESCE(SUM(total_amount), 0) FROM invoices)";
        try (Connection connection = DatabaseConnection.open()) {
            connection.setReadOnly(true);
            try (PreparedStatement statement = connection.prepareStatement(sql);
                 ResultSet result = statement.executeQuery()) {
                if (!result.next()) throw new SQLException("Audit query returned no row.");
                return new AuditSnapshot(result.getInt(1), result.getInt(2), result.getInt(3), result.getInt(4),
                        result.getInt(5), result.getInt(6), result.getInt(7), result.getInt(8), result.getInt(9),
                        result.getBigDecimal(10), result.getBigDecimal(11), result.getBigDecimal(12),
                        result.getBigDecimal(13), result.getBigDecimal(14));
            }
        }
    }

    private int countTablesWithPrefix(String prefix) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT COUNT(*) FROM restaurant_tables WHERE LEFT(table_name, CHAR_LENGTH(?)) = ?")) {
            statement.setString(1, prefix);
            statement.setString(2, prefix);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) throw new SQLException("Fixture audit returned no row.");
                return result.getInt(1);
            }
        }
    }

    private record AuditSnapshot(int tables, int categories, int foods, int promotions,
                                 int openOrders, int paidOrders, int cancelledOrders, int details, int invoices,
                                 BigDecimal detailValue, BigDecimal openDetailValue,
                                 BigDecimal invoiceSubtotal, BigDecimal invoiceDiscount,
                                 BigDecimal invoiceTotal) { }

    private RestaurantTable createTable(String suffix) throws SQLException {
        return adminTables.create(fixturePrefix + suffix, 4, "Prompt 2.3 integration fixture");
    }

    private SessionManager loginStaff() throws Exception {
        SessionManager sessions = new SessionManager();
        new AuthenticationService(accounts, sessions, new PasswordHasher()).login("nhanvien1", "Demo@123");
        return sessions;
    }

    private OrderService orderService(SessionManager sessions) {
        return new OrderService(orders, accounts, sessions);
    }

    private long insertClosedOrder(long tableId, String status) throws SQLException {
        long createdBy = adminSessions.requireSession().accountId();
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO orders(table_id, created_by, status, opened_at, closed_at) "
                             + "VALUES(?, ?, ?, CURRENT_TIMESTAMP, ?)", Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, tableId);
            statement.setLong(2, createdBy);
            statement.setString(3, status);
            statement.setTimestamp(4, Timestamp.from(java.time.Instant.now()));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("MySQL did not return the fixture order ID.");
                return keys.getLong(1);
            }
        }
    }

    private int countOpenOrders(long tableId) throws SQLException {
        return count("SELECT COUNT(*) FROM orders WHERE table_id = ? AND status = 'OPEN'", tableId);
    }

    private int countClosedOrders(long tableId) throws SQLException {
        return count("SELECT COUNT(*) FROM orders WHERE table_id = ? AND status IN ('PAID', 'CANCELLED')", tableId);
    }

    private int countInvoices(long orderId) throws SQLException {
        return count("SELECT COUNT(*) FROM invoices WHERE order_id = ?", orderId);
    }

    private static int count(String sql, long id) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) throw new SQLException("Count query returned no row.");
                return result.getInt(1);
            }
        }
    }

    private List<Long> findFixtureTableIds(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id FROM restaurant_tables WHERE LEFT(table_name, CHAR_LENGTH(?)) = ?")) {
            statement.setString(1, fixturePrefix);
            statement.setString(2, fixturePrefix);
            try (ResultSet result = statement.executeQuery()) {
                List<Long> ids = new ArrayList<>();
                while (result.next()) ids.add(result.getLong(1));
                return ids;
            }
        }
    }

    private static void deleteById(Connection connection, String sql, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.executeUpdate();
        }
    }
}
