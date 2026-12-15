package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.model.Food;
import com.foodmanagement.model.FoodOrder;
import com.foodmanagement.model.InvoiceDetails;
import com.foodmanagement.model.OrderDetail;
import com.foodmanagement.model.OrderStatus;
import com.foodmanagement.model.PaymentMethod;
import com.foodmanagement.model.PaymentRequest;
import com.foodmanagement.model.RestaurantTableStatus;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import com.foodmanagement.security.UserSession;
import com.foodmanagement.service.AuthenticationService;
import com.foodmanagement.service.OrderService;
import com.foodmanagement.service.PaymentService;
import com.foodmanagement.service.InvoicePdfService;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import com.foodmanagement.service.RestaurantTableService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class InvoiceDaoIntegrationTest {
    private static final List<String> TABLES = List.of("roles", "users", "restaurant_tables", "categories",
            "promotions", "foods", "orders", "order_details", "invoices");

    private final UserAccountDao accounts = new UserAccountDao();
    private final CategoryDao categories = new CategoryDao();
    private final PromotionDao promotions = new PromotionDao();
    private final FoodDao foods = new FoodDao();
    private final RestaurantTableDao tables = new RestaurantTableDao();
    private final OrderDao orders = new OrderDao();
    private final InvoiceDao invoices = new InvoiceDao();

    private String fixturePrefix;
    private Map<String, TableFingerprint> baseline;
    private long categoryId;
    private long promotionId;
    private Food food;
    private long tableId;
    @TempDir private Path temporaryDirectory;
    private FoodOrder order;
    private OrderDetail detail;
    private SessionManager adminSessions;
    private OrderService orderService;
    private PaymentService adminPayments;

    @BeforeEach
    void createIsolatedFixture() throws Exception {
        Assumptions.assumeTrue(Boolean.getBoolean("foodmanagement.integrationTest")
                        && com.foodmanagement.config.TestDatabaseSettings.isConfigured(),
                "NOT TESTED: enable integration tests and configure the local database");
        baseline = snapshot();
        fixturePrefix = "testpay_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12) + "_";

        adminSessions = login("admin", "Demo@123");
        orderService = new OrderService(orders, accounts, adminSessions);
        RestaurantTableService tableService = new RestaurantTableService(tables, accounts, adminSessions);
        adminPayments = new PaymentService(invoices, accounts, adminSessions);

        categoryId = categories.create(fixturePrefix + "category", "Prompt 2.1 payment fixture");
        LocalDateTime now = LocalDateTime.now().withNano(0);
        promotionId = promotions.create(fixturePrefix + "promotion", new BigDecimal("10.00"),
                now.minusDays(1), now.plusDays(2), true);
        food = foods.create(fixturePrefix + "food", categoryId, promotionId, new BigDecimal("100.00"),
                "Payment fixture", null, true);
        tableId = tableService.create(fixturePrefix + "table", 4, "Payment fixture").id();
        order = orderService.openOrCreateForTable(tableId);
        detail = orderService.addFoodToOpenOrder(order.id(), food.id(), 1);
    }

    @AfterEach
    void removeFixtureAndVerifyAllNineTablesAreUnchanged() throws Exception {
        if (fixturePrefix == null) return;
        cleanupFixture();
        assertEquals(baseline, snapshot(), "All nine table fingerprints must match after fixture cleanup.");
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void cashPaymentStoresEveryAmountClosesOrderFreesTableAndKeepsHistoricalSnapshots() throws Exception {
        var quote = adminPayments.quoteOrder(order.id());
        assertEquals(new BigDecimal("100.00"), quote.subtotal());
        assertEquals(new BigDecimal("10.00"), quote.discountAmount());
        assertEquals(new BigDecimal("90.00"), quote.totalAmount());

        InvoiceDetails paid = adminPayments.pay(new PaymentRequest(order.id(), PaymentMethod.CASH,
                new BigDecimal("100.00"), quote));

        assertEquals("INV-" + order.id(), paid.invoice().invoiceNumber());
        assertEquals(order.id(), paid.invoice().orderId());
        assertEquals(1L, paid.invoice().settledBy());
        assertEquals(new BigDecimal("100.00"), paid.invoice().subtotal());
        assertEquals(new BigDecimal("10.00"), paid.invoice().discountAmount());
        assertEquals(new BigDecimal("90.00"), paid.invoice().totalAmount());
        assertEquals(new BigDecimal("100.00"), paid.invoice().amountReceived());
        assertEquals(new BigDecimal("10.00"), paid.invoice().changeAmount());
        assertEquals(PaymentMethod.CASH, paid.invoice().paymentMethod());
        assertNotNull(paid.invoice().paidAt());
        assertEquals(List.of(detail), paid.lines());
        assertEquals(paid, adminPayments.findInvoiceById(paid.invoice().id()).orElseThrow());
        assertEquals(paid, adminPayments.findInvoiceByOrderId(order.id()).orElseThrow());
        assertEquals(OrderStatus.PAID, orders.findById(order.id()).orElseThrow().status());
        assertFalse(tables.hasOpenOrder(tableId));
        assertEquals(RestaurantTableStatus.AVAILABLE,
                tables.findById(tableId).orElseThrow().serviceStatus());

        InvoicePaymentException duplicate = assertThrows(InvoicePaymentException.class,
                () -> adminPayments.pay(new PaymentRequest(order.id(), PaymentMethod.CASH,
                        new BigDecimal("100.00"), quote)));
        assertTrue(duplicate.reason() == InvoicePaymentException.Reason.ORDER_NOT_OPEN
                || duplicate.reason() == InvoicePaymentException.Reason.INVOICE_EXISTS);
        assertEquals(1, invoiceCount(order.id()));

        LocalDateTime now = LocalDateTime.now().withNano(0);
        assertTrue(promotions.update(promotionId, fixturePrefix + "promotion", new BigDecimal("25.00"),
                now.minusDays(1), now.plusDays(2), true));
        assertNotNull(foods.update(food.id(), fixturePrefix + "renamed_food", categoryId, promotionId,
                new BigDecimal("240.00"), food.description(), food.imagePath(), true));
        InvoiceDetails historical = adminPayments.findInvoiceByOrderId(order.id()).orElseThrow();
        assertEquals(new BigDecimal("90.00"), historical.invoice().totalAmount());
        assertEquals(fixturePrefix + "food", historical.lines().getFirst().foodNameSnapshot());
        assertEquals(new BigDecimal("100.00"), historical.lines().getFirst().unitPrice());

        FoodOrder nextOrder = orderService.openOrCreateForTable(tableId);
        assertNotEquals(order.id(), nextOrder.id());
        assertEquals(RestaurantTableStatus.OCCUPIED,
                tables.findById(tableId).orElseThrow().serviceStatus());
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void simulatedTransferUsesBackendTotalAndRejectsStaleConfirmedQuote() throws Exception {
        var confirmed = adminPayments.quoteOrder(order.id());
        orderService.changeDetailQuantity(order.id(), detail.id(), 1);

        InvoicePaymentException changed = assertThrows(InvoicePaymentException.class,
                () -> adminPayments.pay(new PaymentRequest(order.id(), PaymentMethod.TRANSFER_SIMULATED,
                        null, confirmed)));
        assertEquals(InvoicePaymentException.Reason.QUOTE_CHANGED, changed.reason());
        assertEquals(OrderStatus.OPEN, orders.findById(order.id()).orElseThrow().status());
        assertEquals(RestaurantTableStatus.OCCUPIED, tables.findById(tableId).orElseThrow().serviceStatus());
        assertEquals(0, invoiceCount(order.id()));

        var current = adminPayments.quoteOrder(order.id());
        InvoiceDetails paid = adminPayments.pay(new PaymentRequest(order.id(), PaymentMethod.TRANSFER_SIMULATED,
                null, current));
        assertEquals(new BigDecimal("180.00"), paid.invoice().totalAmount());
        assertEquals(paid.invoice().totalAmount(), paid.invoice().amountReceived());
        assertEquals(new BigDecimal("0.00"), paid.invoice().changeAmount());
        assertEquals(PaymentMethod.TRANSFER_SIMULATED, paid.invoice().paymentMethod());
        assertEquals(2, paid.lines().getFirst().quantity());
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void concurrentPaymentsCreateExactlyOneInvoice() throws Exception {
        var quote = adminPayments.quoteOrder(order.id());
        SessionManager staffSessions = login("nhanvien1", "Demo@123");
        PaymentService staffPayments = new PaymentService(invoices, accounts, staffSessions);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<Boolean> admin = executor.submit(() -> {
                start.await();
                try {
                    adminPayments.pay(new PaymentRequest(order.id(), PaymentMethod.CASH,
                            new BigDecimal("90.00"), quote));
                    return true;
                } catch (InvoicePaymentException expectedLoser) {
                    return false;
                }
            });
            Future<Boolean> staff = executor.submit(() -> {
                start.await();
                try {
                    staffPayments.pay(new PaymentRequest(order.id(), PaymentMethod.TRANSFER_SIMULATED,
                            null, quote));
                    return true;
                } catch (InvoicePaymentException expectedLoser) {
                    return false;
                }
            });
            start.countDown();
            assertNotEquals(admin.get(20, TimeUnit.SECONDS), staff.get(20, TimeUnit.SECONDS));
        } finally {
            executor.shutdownNow();
        }
        assertEquals(1, invoiceCount(order.id()));
        assertEquals(OrderStatus.PAID, orders.findById(order.id()).orElseThrow().status());
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void rollbackAfterInvoiceInsertLeavesOrderOpenAndTableOccupied() throws Exception {
        var quote = adminPayments.quoteOrder(order.id());
        AtomicBoolean invoiceInsertCompleted = new AtomicBoolean();
        InvoiceDao failingDao = new InvoiceDao(() -> failOrderUpdateAfterInvoiceInsert(
                DatabaseConnection.open(), invoiceInsertCompleted));
        PaymentService failingPayments = new PaymentService(failingDao, accounts, adminSessions);

        SQLException failure = assertThrows(SQLException.class,
                () -> failingPayments.pay(new PaymentRequest(order.id(), PaymentMethod.CASH,
                        new BigDecimal("90.00"), quote)));

        assertEquals("HY000", failure.getSQLState());
        assertTrue(invoiceInsertCompleted.get(), "The injected failure must happen after INSERT completed.");
        assertEquals(0, invoiceCount(order.id()), "The inserted invoice must be rolled back.");
        assertEquals(OrderStatus.OPEN, orders.findById(order.id()).orElseThrow().status());
        assertTrue(tables.hasOpenOrder(tableId));
        assertEquals(RestaurantTableStatus.OCCUPIED, tables.findById(tableId).orElseThrow().serviceStatus());
        assertEquals(List.of(detail), orders.findDetailsByOrderId(order.id()));
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void paymentTransactionRechecksThatTheSessionAccountIsStillActive() throws Exception {
        var quote = adminPayments.quoteOrder(order.id());
        long staffRoleId = accounts.findRoles().stream().filter(role -> role.code().equals("STAFF"))
                .findFirst().orElseThrow().id();
        String username = fixturePrefix + "staff";
        accounts.create(username, new PasswordHasher().hash("Staff@123"), "Payment test staff", staffRoleId);
        var actor = accounts.findByUsername(username).orElseThrow();
        SessionManager staffSessions = new SessionManager();
        staffSessions.start(new UserSession(actor.user().id(), username, actor.user().fullName(), RoleCode.STAFF));
        InvoiceDao transactionRecheckDao = new InvoiceDao(() -> deactivateActorBeforeConnection(actor.user().id()));
        PaymentService staffPayments = new PaymentService(transactionRecheckDao, accounts, staffSessions);

        InvoicePaymentException inactive = assertThrows(InvoicePaymentException.class,
                () -> staffPayments.pay(new PaymentRequest(order.id(), PaymentMethod.CASH,
                        new BigDecimal("90.00"), quote)));

        assertEquals(InvoicePaymentException.Reason.ACTOR_INACTIVE, inactive.reason());
        assertEquals(OrderStatus.OPEN, orders.findById(order.id()).orElseThrow().status());
        assertEquals(0, invoiceCount(order.id()));
        assertTrue(tables.hasOpenOrder(tableId));
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void pdfUsesPaidLineAndInvoiceSnapshotsAfterCurrentFoodAndPromotionChangeWithoutWritingDatabase()
            throws Exception {
        var quote = adminPayments.quoteOrder(order.id());
        InvoiceDetails paid = adminPayments.pay(new PaymentRequest(order.id(), PaymentMethod.CASH,
                new BigDecimal("100.00"), quote));
        assertEquals(new BigDecimal("100.00"), paid.invoice().subtotal());
        assertEquals(new BigDecimal("10.00"), paid.invoice().discountAmount());
        assertEquals(new BigDecimal("90.00"), paid.invoice().totalAmount());

        String changedFoodName = fixturePrefix + "current_food_name";
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement foodUpdate = connection.prepareStatement(
                     "UPDATE foods SET name = ?, price = ? WHERE id = ?");
             PreparedStatement promotionUpdate = connection.prepareStatement(
                     "UPDATE promotions SET discount_percent = ? WHERE id = ?")) {
            foodUpdate.setString(1, changedFoodName);
            foodUpdate.setBigDecimal(2, new BigDecimal("240.00"));
            foodUpdate.setLong(3, food.id());
            assertEquals(1, foodUpdate.executeUpdate());
            promotionUpdate.setBigDecimal(1, new BigDecimal("25.00"));
            promotionUpdate.setLong(2, promotionId);
            assertEquals(1, promotionUpdate.executeUpdate());
        }

        InvoiceDetails historical = adminPayments.findInvoiceById(paid.invoice().id()).orElseThrow();
        assertEquals(paid.invoice(), historical.invoice());
        assertEquals(detail, historical.lines().getFirst());
        Map<String, TableFingerprint> beforeExport = snapshot();
        Path pdf = temporaryDirectory.resolve("historical-invoice.pdf");

        new InvoicePdfService().write(historical, pdf);

        assertTrue(Files.isRegularFile(pdf));
        assertEquals(beforeExport, snapshot(), "PDF export must be read-only across all nine tables.");
        try (PDDocument document = Loader.loadPDF(pdf.toFile())) {
            String text = new PDFTextStripper().getText(document);
            assertTrue(text.contains(detail.foodNameSnapshot()), text);
            assertFalse(text.contains(changedFoodName), text);
            assertTrue(text.contains("100 ₫"), text);
            assertTrue(text.contains("10 ₫"), text);
            assertTrue(text.contains("90 ₫"), text);
            assertTrue(text.contains(fixturePrefix + "table"), text);
            assertTrue(text.contains("Quản trị demo"), text);
        }
        assertEquals(OrderStatus.PAID, orders.findById(order.id()).orElseThrow().status());
        assertEquals(1, invoiceCount(order.id()));
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void paymentSerializesAgainstOrderEditUsingTableThenOrderLocks() throws Exception {
        var quote = adminPayments.quoteOrder(order.id());
        CountDownLatch orderLocked = new CountDownLatch(1);
        CountDownLatch releasePayment = new CountDownLatch(1);
        InvoiceDao pausingDao = new InvoiceDao(() -> pauseAfterOrderLock(DatabaseConnection.open(),
                orderLocked, releasePayment));
        PaymentService pausingPayments = new PaymentService(pausingDao, accounts, adminSessions);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<InvoiceDetails> payment = executor.submit(() -> pausingPayments.pay(
                    new PaymentRequest(order.id(), PaymentMethod.CASH, new BigDecimal("90.00"), quote)));
            assertTrue(orderLocked.await(10, TimeUnit.SECONDS), "Payment must acquire the table and order locks.");
            CountDownLatch editAttemptingTableLock = new CountDownLatch(1);
            Future<Boolean> edit = executor.submit(() -> {
                editAttemptingTableLock.countDown();
                try {
                    orderService.changeDetailQuantity(order.id(), detail.id(), 1);
                    return true;
                } catch (com.foodmanagement.service.BusinessException expectedClosedOrder) {
                    return false;
                }
            });
            assertTrue(editAttemptingTableLock.await(5, TimeUnit.SECONDS));
            releasePayment.countDown();

            InvoiceDetails paid = payment.get(15, TimeUnit.SECONDS);
            assertFalse(paid.lines().isEmpty());
            assertFalse(edit.get(15, TimeUnit.SECONDS),
                    "Order edit must observe PAID after waiting for the same table and order locks.");
            assertEquals(OrderStatus.PAID, orders.findById(order.id()).orElseThrow().status());
        } finally {
            releasePayment.countDown();
            executor.shutdownNow();
        }
        assertEquals(1, invoiceCount(order.id()));
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void paymentSerializesAgainstCancellationUsingTableThenOrderLocks() throws Exception {
        var quote = adminPayments.quoteOrder(order.id());
        CountDownLatch orderLocked = new CountDownLatch(1);
        CountDownLatch releasePayment = new CountDownLatch(1);
        InvoiceDao pausingDao = new InvoiceDao(() -> pauseAfterOrderLock(DatabaseConnection.open(),
                orderLocked, releasePayment));
        PaymentService pausingPayments = new PaymentService(pausingDao, accounts, adminSessions);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<InvoiceDetails> payment = executor.submit(() -> pausingPayments.pay(
                    new PaymentRequest(order.id(), PaymentMethod.CASH, new BigDecimal("90.00"), quote)));
            assertTrue(orderLocked.await(10, TimeUnit.SECONDS), "Payment must acquire the table and order locks.");
            CountDownLatch cancelAttemptingTableLock = new CountDownLatch(1);
            Future<Boolean> cancellation = executor.submit(() -> cancelOpenOrder(order.id(), cancelAttemptingTableLock));
            assertTrue(cancelAttemptingTableLock.await(5, TimeUnit.SECONDS));
            releasePayment.countDown();

            InvoiceDetails paid = payment.get(15, TimeUnit.SECONDS);
            assertFalse(paid.lines().isEmpty());
            assertFalse(cancellation.get(15, TimeUnit.SECONDS),
                    "Cancellation must observe PAID after waiting for the same table and order locks.");
            assertEquals(OrderStatus.PAID, orders.findById(order.id()).orElseThrow().status());
        } finally {
            releasePayment.countDown();
            executor.shutdownNow();
        }
        assertEquals(1, invoiceCount(order.id()));
    }

    private SessionManager login(String username, String password) throws Exception {
        SessionManager sessions = new SessionManager();
        new AuthenticationService(accounts, sessions, new PasswordHasher()).login(username, password);
        return sessions;
    }

    private int invoiceCount(long orderId) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT COUNT(*) FROM invoices WHERE order_id = ?")) {
            statement.setLong(1, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1);
            }
        }
    }

    private boolean cancelOpenOrder(long orderId, CountDownLatch attemptingLock) throws SQLException {
        try (Connection connection = DatabaseConnection.open()) {
            connection.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            connection.setAutoCommit(false);
            try {
                long targetTableId;
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT table_id FROM orders WHERE id = ?")) {
                    statement.setLong(1, orderId);
                    try (ResultSet result = statement.executeQuery()) {
                        if (!result.next()) throw new SQLException("Test order disappeared.");
                        targetTableId = result.getLong(1);
                    }
                }
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT is_active FROM restaurant_tables WHERE id = ? FOR UPDATE")) {
                    statement.setLong(1, targetTableId);
                    attemptingLock.countDown();
                    try (ResultSet result = statement.executeQuery()) {
                        if (!result.next()) throw new SQLException("Test table disappeared.");
                    }
                }
                boolean open;
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT status FROM orders WHERE id = ? FOR UPDATE")) {
                    statement.setLong(1, orderId);
                    try (ResultSet result = statement.executeQuery()) {
                        open = result.next() && "OPEN".equals(result.getString(1));
                    }
                }
                if (open) {
                    try (PreparedStatement statement = connection.prepareStatement(
                            "UPDATE orders SET status = 'CANCELLED', closed_at = CURRENT_TIMESTAMP "
                                    + "WHERE id = ? AND status = 'OPEN'")) {
                        statement.setLong(1, orderId);
                        open = statement.executeUpdate() == 1;
                    }
                }
                connection.commit();
                return open;
            } catch (SQLException | RuntimeException failure) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        }
    }

    private static Connection failOrderUpdateAfterInvoiceInsert(Connection delegate, AtomicBoolean inserted) {
        return proxy(Connection.class, delegate, (connection, method, arguments) -> {
            Object value = invoke(connection, method, arguments);
            if ("prepareStatement".equals(method.getName()) && arguments != null && arguments.length > 0
                    && arguments[0] instanceof String sql) {
                PreparedStatement statement = (PreparedStatement) value;
                if (sql.startsWith("INSERT INTO invoices")) {
                    return proxy(PreparedStatement.class, statement, (prepared, preparedMethod, preparedArgs) -> {
                        Object result = invoke(prepared, preparedMethod, preparedArgs);
                        if ("executeUpdate".equals(preparedMethod.getName())) inserted.set(true);
                        return result;
                    });
                }
                if (sql.startsWith("UPDATE orders SET status = 'PAID'") ) {
                    return proxy(PreparedStatement.class, statement, (prepared, preparedMethod, preparedArgs) -> {
                        if ("executeUpdate".equals(preparedMethod.getName()) && inserted.get()) {
                            throw new SQLException("Injected failure after invoice insert.", "HY000");
                        }
                        return invoke(prepared, preparedMethod, preparedArgs);
                    });
                }
            }
            return value;
        });
    }

    private static Connection deactivateActorBeforeConnection(long actorId) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE users SET is_active = FALSE WHERE id = ?")) {
            statement.setLong(1, actorId);
            if (statement.executeUpdate() != 1) throw new SQLException("Test actor could not be deactivated.");
        }
        return DatabaseConnection.open();
    }

    private static Connection pauseAfterOrderLock(Connection delegate, CountDownLatch acquired,
                                                  CountDownLatch release) {
        return proxy(Connection.class, delegate, (connection, method, arguments) -> {
            Object value = invoke(connection, method, arguments);
            if ("prepareStatement".equals(method.getName()) && arguments != null && arguments.length > 0
                    && "SELECT table_id, status FROM orders WHERE id = ? FOR UPDATE".equals(arguments[0])) {
                PreparedStatement statement = (PreparedStatement) value;
                return proxy(PreparedStatement.class, statement, (prepared, preparedMethod, preparedArgs) -> {
                    Object result = invoke(prepared, preparedMethod, preparedArgs);
                    if ("executeQuery".equals(preparedMethod.getName())) {
                        return proxy(ResultSet.class, result, (rows, rowMethod, rowArgs) -> {
                            Object row = invoke(rows, rowMethod, rowArgs);
                            if ("next".equals(rowMethod.getName()) && Boolean.TRUE.equals(row)
                                    && acquired.getCount() != 0) {
                                acquired.countDown();
                                if (!release.await(10, TimeUnit.SECONDS)) {
                                    throw new SQLException("Timed out waiting to release the payment lock.");
                                }
                            }
                            return row;
                        });
                    }
                    return result;
                });
            }
            return value;
        });
    }

    private void cleanupFixture() throws SQLException {
        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try {
                List<Long> tableIds = ids(connection, "SELECT id FROM restaurant_tables WHERE table_name LIKE ?",
                        fixturePrefix + "%");
                for (long foundTableId : tableIds) {
                    for (long orderId : ids(connection, "SELECT id FROM orders WHERE table_id = ?", foundTableId)) {
                        delete(connection, "DELETE FROM invoices WHERE order_id = ?", orderId);
                        delete(connection, "DELETE FROM order_details WHERE order_id = ?", orderId);
                        delete(connection, "DELETE FROM orders WHERE id = ?", orderId);
                    }
                    delete(connection, "DELETE FROM restaurant_tables WHERE id = ?", foundTableId);
                }
                deleteByPrefix(connection, "foods", "name");
                deleteByPrefix(connection, "promotions", "name");
                deleteByPrefix(connection, "categories", "name");
                deleteByPrefix(connection, "users", "username");
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        }
    }

    private void deleteByPrefix(Connection connection, String table, String column) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "DELETE FROM " + table + " WHERE LEFT(" + column + ", CHAR_LENGTH(?)) = ?")) {
            statement.setString(1, fixturePrefix);
            statement.setString(2, fixturePrefix);
            statement.executeUpdate();
        }
    }

    private static List<Long> ids(Connection connection, String sql, Object value) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            if (value instanceof String text) statement.setString(1, text);
            else statement.setLong(1, (long) value);
            try (ResultSet result = statement.executeQuery()) {
                List<Long> values = new ArrayList<>();
                while (result.next()) values.add(result.getLong(1));
                return values;
            }
        }
    }

    private static void delete(Connection connection, String sql, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.executeUpdate();
        }
    }

    private Map<String, TableFingerprint> snapshot() throws Exception {
        Map<String, TableFingerprint> result = new LinkedHashMap<>();
        try (Connection connection = DatabaseConnection.open()) {
            connection.setReadOnly(true);
            for (String table : TABLES) {
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                long count = 0;
                try (Statement statement = connection.createStatement();
                     ResultSet rows = statement.executeQuery("SELECT * FROM " + table + " ORDER BY id")) {
                    int columns = rows.getMetaData().getColumnCount();
                    while (rows.next()) {
                        for (int column = 1; column <= columns; column++) {
                            Object value = rows.getObject(column);
                            byte[] bytes = value == null ? new byte[0]
                                    : String.valueOf(value).getBytes(StandardCharsets.UTF_8);
                            digest.update((byte) (value == null ? 0 : 1));
                            digest.update((byte) (bytes.length >>> 24));
                            digest.update((byte) (bytes.length >>> 16));
                            digest.update((byte) (bytes.length >>> 8));
                            digest.update((byte) bytes.length);
                            digest.update(bytes);
                        }
                        count++;
                    }
                }
                result.put(table, new TableFingerprint(count, HexFormat.of().formatHex(digest.digest())));
            }
        }
        return Map.copyOf(result);
    }

    private static <T> T proxy(Class<T> type, Object delegate, ProxyAction action) {
        Object instance = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (proxy, method, arguments) -> action.invoke(delegate, method, arguments));
        return type.cast(instance);
    }

    private static Object invoke(Object delegate, java.lang.reflect.Method method, Object[] arguments)
            throws Throwable {
        try {
            return method.invoke(delegate, arguments);
        } catch (InvocationTargetException failure) {
            throw failure.getCause();
        }
    }

    @FunctionalInterface
    private interface ProxyAction {
        Object invoke(Object target, java.lang.reflect.Method method, Object[] arguments) throws Throwable;
    }

    private record TableFingerprint(long rows, String sha256) { }
}
