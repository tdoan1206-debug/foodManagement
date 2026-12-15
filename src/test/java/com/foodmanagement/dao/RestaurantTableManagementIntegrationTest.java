package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.model.RestaurantTable;
import com.foodmanagement.model.RestaurantTableStatus;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.service.AuthenticationService;
import com.foodmanagement.service.BusinessException;
import com.foodmanagement.service.RestaurantTableService;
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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class RestaurantTableManagementIntegrationTest {
    private final RestaurantTableDao tables = new RestaurantTableDao();
    private final UserAccountDao accounts = new UserAccountDao();
    private String fixturePrefix;
    private SessionManager adminSessions;
    private RestaurantTableService adminService;

    @BeforeEach
    void loginAsAdminAndPrepareFixturePrefix() throws Exception {
        Assumptions.assumeTrue(Boolean.getBoolean("foodmanagement.integrationTest")
                        && com.foodmanagement.config.TestDatabaseSettings.isConfigured(),
                "NOT TESTED: enable integration tests and configure local database.properties");
        fixturePrefix = "testday5_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12) + "_";
        adminSessions = new SessionManager();
        new AuthenticationService(accounts, adminSessions, new PasswordHasher()).login("admin", "Demo@123");
        adminService = new RestaurantTableService(tables, accounts, adminSessions);
    }

    @AfterEach
    void removeOnlyRowsUnderThisRandomFixturePrefix() throws SQLException {
        if (fixturePrefix == null) return;
        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try {
                List<Long> fixtureTableIds = findFixtureTableIds(connection);
                for (long tableId : fixtureTableIds) {
                    List<Long> fixtureOrderIds = new ArrayList<>();
                    try (PreparedStatement statement = connection.prepareStatement(
                            "SELECT id FROM orders WHERE table_id = ?")) {
                        statement.setLong(1, tableId);
                        try (ResultSet result = statement.executeQuery()) {
                            while (result.next()) fixtureOrderIds.add(result.getLong(1));
                        }
                    }
                    for (long orderId : fixtureOrderIds) {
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
    }

    @Test
    void adminCrudUsesDatabaseCollationAndUniqueConstraintAsFinalGuard() throws Exception {
        RestaurantTable first = createTable("crud-first", 1, "  Cửa sổ  ");
        assertEquals(1, first.capacity());
        assertEquals("Cửa sổ", first.note());
        assertTrue(first.active());
        assertEquals(RestaurantTableStatus.AVAILABLE, first.serviceStatus());

        RestaurantTable sameName = adminService.update(first.id(), first.name(), 100, null);
        assertEquals(first.name(), sameName.name(), "Updating while retaining its own name is valid");
        assertEquals(100, sameName.capacity());
        assertNull(sameName.note());
        assertThrows(BusinessException.class,
                () -> adminService.create(first.name().toUpperCase(java.util.Locale.ROOT), 4, null));
        createTable("Bàn", 4, null);
        assertThrows(BusinessException.class,
                () -> adminService.create(fixturePrefix + "Ban", 4, null),
                "Duplicate checks must follow the schema's accent-insensitive collation");

        RestaurantTable second = createTable("crud-second", 4, null);
        assertThrows(BusinessException.class,
                () -> adminService.update(second.id(), first.name(), 4, null));
        adminService.deactivate(first.id());
        assertEquals(RestaurantTableStatus.INACTIVE, adminService.findById(first.id()).orElseThrow().serviceStatus());
        adminService.activate(first.id());
        assertEquals(RestaurantTableStatus.AVAILABLE, adminService.findById(first.id()).orElseThrow().serviceStatus());
        adminService.delete(second.id());
        assertTrue(adminService.findById(second.id()).isEmpty());

        raceCreateSameName();
    }

    @Test
    void openOrdersBlockDeactivationAndDeletionButAllowDescriptiveUpdates() throws Exception {
        RestaurantTable table = createTable("open-order", 4, null);
        long orderId = insertOrder(table.id(), "OPEN");

        BusinessException deactivate = assertThrows(BusinessException.class,
                () -> adminService.deactivate(table.id()));
        assertTrue(deactivate.getMessage().contains("đơn phục vụ"));
        assertThrows(BusinessException.class, () -> adminService.delete(table.id()));

        RestaurantTable updated = adminService.update(table.id(), fixturePrefix + "open-order-renamed", 6, null);
        assertEquals(RestaurantTableStatus.OCCUPIED, updated.serviceStatus());
        assertTrue(tables.hasOpenOrder(table.id()));
        assertTrue(tables.hasOrderHistory(table.id()));
        assertEquals(table.id(), orderTableId(orderId), "Editing descriptive fields must not move its order");
    }

    @Test
    void historicalPaidAndCancelledOrdersAllowDeactivationButPreventDeletion() throws Exception {
        RestaurantTable table = createTable("history", 4, null);
        long paidOrder = insertOrder(table.id(), "PAID");
        insertInvoice(paidOrder);
        long cancelledOrder = insertOrder(table.id(), "CANCELLED");

        assertFalse(tables.hasOpenOrder(table.id()));
        assertTrue(tables.hasOrderHistory(table.id()));
        adminService.deactivate(table.id());
        assertEquals(RestaurantTableStatus.INACTIVE, adminService.findById(table.id()).orElseThrow().serviceStatus());
        BusinessException delete = assertThrows(BusinessException.class, () -> adminService.delete(table.id()));
        assertTrue(delete.getMessage().contains("bảo toàn lịch sử"));
        assertEquals(table.id(), orderTableId(paidOrder));
        assertEquals(table.id(), orderTableId(cancelledOrder));
    }

    @Test
    void inconsistentInactiveOpenOrderIsReportedAndNeverAutomaticallyChanged() throws Exception {
        RestaurantTable table = createTable("inconsistent", 4, null);
        adminService.deactivate(table.id());
        insertOrder(table.id(), "OPEN");

        RestaurantTable flagged = tables.findStatusInconsistencies().stream()
                .filter(row -> row.id() == table.id()).findFirst().orElseThrow();
        assertEquals(RestaurantTableStatus.INACTIVE, flagged.serviceStatus());
        assertTrue(flagged.hasInactiveOpenOrder());
        assertThrows(BusinessException.class, () -> adminService.activate(table.id()));
        assertThrows(BusinessException.class, () -> adminService.deactivate(table.id()));
        assertThrows(BusinessException.class,
                () -> adminService.update(table.id(), fixturePrefix + "changed", 8, "Không được tự sửa"));
        assertThrows(BusinessException.class, () -> adminService.delete(table.id()));

        RestaurantTable unchanged = adminService.findById(table.id()).orElseThrow();
        assertFalse(unchanged.active());
        assertEquals(table.name(), unchanged.name());
        assertEquals(table.capacity(), unchanged.capacity());
        assertTrue(unchanged.hasOpenOrder());
    }

    @Test
    void deactivationSerializesWithOpenOrderCreationUsingTheTableRowLock() throws Exception {
        RestaurantTable table = createTable("lock-coordination", 4, null);
        CountDownLatch orderWriterLockedTable = new CountDownLatch(1);
        CountDownLatch allowOrderCommit = new CountDownLatch(1);
        CountDownLatch deactivationStarted = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Long> orderWriter = executor.submit(
                    () -> insertOpenOrderAfterLockingTable(table.id(), orderWriterLockedTable, allowOrderCommit));
            assertTrue(orderWriterLockedTable.await(5, TimeUnit.SECONDS));

            Future<Boolean> deactivation = executor.submit(() -> {
                deactivationStarted.countDown();
                try {
                    adminService.deactivate(table.id());
                    return false;
                } catch (BusinessException expected) {
                    return expected.getMessage().contains("đơn phục vụ");
                }
            });
            assertTrue(deactivationStarted.await(5, TimeUnit.SECONDS));
            Thread.sleep(100);
            assertFalse(deactivation.isDone(), "Deactivation should wait for the order transaction holding the table lock");

            allowOrderCommit.countDown();
            orderWriter.get(10, TimeUnit.SECONDS);
            assertTrue(deactivation.get(10, TimeUnit.SECONDS));
            RestaurantTable after = adminService.findById(table.id()).orElseThrow();
            assertTrue(after.active());
            assertEquals(RestaurantTableStatus.OCCUPIED, after.serviceStatus());
        } finally {
            allowOrderCommit.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void staffCanReadButCannotWriteAndAnonymousUsersCannotRead() throws Exception {
        RestaurantTable fixture = createTable("permissions", 4, null);
        SessionManager staffSessions = new SessionManager();
        new AuthenticationService(accounts, staffSessions, new PasswordHasher()).login("nhanvien1", "Demo@123");
        RestaurantTableService staffService = new RestaurantTableService(tables, accounts, staffSessions);

        assertTrue(staffService.findAll().stream().anyMatch(table -> table.id() == fixture.id()));
        assertTrue(staffService.search("permissions", RestaurantTableStatus.AVAILABLE).stream()
                .anyMatch(table -> table.id() == fixture.id()));
        assertThrows(SecurityException.class, () -> staffService.create(fixturePrefix + "staff", 4, null));
        assertThrows(SecurityException.class,
                () -> staffService.update(fixture.id(), fixture.name(), 5, null));
        assertThrows(SecurityException.class, () -> staffService.deactivate(fixture.id()));
        assertThrows(SecurityException.class, () -> staffService.activate(fixture.id()));
        assertThrows(SecurityException.class, () -> staffService.delete(fixture.id()));

        RestaurantTableService anonymousService = new RestaurantTableService(tables, accounts, new SessionManager());
        assertThrows(SecurityException.class, anonymousService::findAll);
        assertThrows(SecurityException.class, () -> anonymousService.search(null, null));
    }

    private void raceCreateSameName() throws Exception {
        String name = fixturePrefix + "concurrent-name";
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Long> first = executor.submit(() -> createAfter(start, name));
            Future<Long> second = executor.submit(() -> createAfter(start, name));
            start.countDown();
            long firstId = first.get(15, TimeUnit.SECONDS);
            long secondId = second.get(15, TimeUnit.SECONDS);
            assertTrue((firstId > 0) ^ (secondId > 0), "Only one concurrent create may claim a UNIQUE name");
            assertEquals(1, adminService.search(name, null).size());
        } finally {
            executor.shutdownNow();
        }
    }

    private long createAfter(CountDownLatch start, String name) throws Exception {
        assertTrue(start.await(5, TimeUnit.SECONDS));
        try {
            return adminService.create(name, 4, null).id();
        } catch (BusinessException duplicate) {
            return -1;
        }
    }

    private RestaurantTable createTable(String suffix, int capacity, String note) throws SQLException {
        RestaurantTable table = adminService.create(fixturePrefix + suffix, capacity, note);
        return table;
    }

    private long insertOrder(long tableId, String status) throws SQLException {
        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try {
                long createdBy;
                try (PreparedStatement user = connection.prepareStatement("SELECT id FROM users ORDER BY id LIMIT 1");
                     ResultSet result = user.executeQuery()) {
                    if (!result.next()) throw new SQLException("Integration fixture requires an existing user.");
                    createdBy = result.getLong(1);
                }
                long orderId;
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
                        orderId = keys.getLong(1);
                    }
                }
                connection.commit();
                return orderId;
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

    private long insertOpenOrderAfterLockingTable(long tableId, CountDownLatch locked, CountDownLatch allowCommit)
            throws Exception {
        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement lock = connection.prepareStatement(
                        "SELECT is_active FROM restaurant_tables WHERE id = ? FOR UPDATE")) {
                    lock.setLong(1, tableId);
                    try (ResultSet result = lock.executeQuery()) {
                        if (!result.next() || !result.getBoolean(1)) {
                            throw new SQLException("The fixture table must be active before opening an order.");
                        }
                    }
                }
                locked.countDown();
                if (!allowCommit.await(10, TimeUnit.SECONDS)) {
                    throw new SQLException("Timed out while coordinating the order fixture.");
                }
                long createdBy;
                try (PreparedStatement user = connection.prepareStatement("SELECT id FROM users ORDER BY id LIMIT 1");
                     ResultSet result = user.executeQuery()) {
                    if (!result.next()) throw new SQLException("Integration fixture requires an existing user.");
                    createdBy = result.getLong(1);
                }
                long orderId;
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO orders(table_id, created_by, status, opened_at, closed_at) "
                                + "VALUES(?, ?, 'OPEN', CURRENT_TIMESTAMP, NULL)", Statement.RETURN_GENERATED_KEYS)) {
                    statement.setLong(1, tableId);
                    statement.setLong(2, createdBy);
                    statement.executeUpdate();
                    try (ResultSet keys = statement.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("MySQL did not return the fixture order ID.");
                        orderId = keys.getLong(1);
                    }
                }
                connection.commit();
                return orderId;
            } catch (Exception exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    exception.addSuppressed(rollbackFailure);
                }
                throw exception;
            }
        }
    }

    private void insertInvoice(long orderId) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement user = connection.prepareStatement("SELECT id FROM users ORDER BY id LIMIT 1");
             ResultSet result = user.executeQuery()) {
            if (!result.next()) throw new SQLException("Integration fixture requires an existing user.");
            long settledBy = result.getLong(1);
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO invoices(invoice_number, order_id, settled_by, subtotal, discount_amount, "
                            + "total_amount, amount_received, change_amount, payment_method) "
                            + "VALUES(?, ?, ?, 100.00, 0.00, 100.00, 100.00, 0.00, 'CASH')")) {
                String marker = fixturePrefix.substring("testday5_".length(), fixturePrefix.length() - 1);
                statement.setString(1, "T5-" + marker + "-" + orderId);
                statement.setLong(2, orderId);
                statement.setLong(3, settledBy);
                statement.executeUpdate();
            }
        }
    }

    private long orderTableId(long orderId) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement("SELECT table_id FROM orders WHERE id = ?")) {
            statement.setLong(1, orderId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) throw new SQLException("Fixture order disappeared.");
                return result.getLong(1);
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
