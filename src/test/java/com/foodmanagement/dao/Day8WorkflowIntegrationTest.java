package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.config.TestDatabaseSettings;
import com.foodmanagement.model.*;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import com.foodmanagement.service.*;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Exercises the same persisted sale through POS, receipts, statistics and both dashboards. */
class Day8WorkflowIntegrationTest {
    private final SessionManager sessions = new SessionManager();
    private final UserAccountDao accounts = new UserAccountDao();
    private final OrderDao orders = new OrderDao();
    private final InvoiceDao invoices = new InvoiceDao();
    private final OrderService pos = new OrderService(orders, accounts, sessions);
    private final PaymentService payments = new PaymentService(invoices, accounts, sessions);
    private final InvoiceHistoryService history = new InvoiceHistoryService(invoices, accounts, sessions);
    private final StatisticsService statistics = new StatisticsService(new StatisticsDao(), accounts, sessions);
    private final DashboardService dashboard = new DashboardService(new DashboardDao(), history, statistics,
            accounts, sessions);
    private UserSession admin, staff;
    private long category, promotion, table, food;
    private boolean committed;
    private String name;
    @TempDir Path directory;

    @BeforeEach void prepare() throws Exception {
        Assumptions.assumeTrue(Boolean.getBoolean("foodmanagement.integrationTest"));
        assertTrue(TestDatabaseSettings.isConfigured());
        try (var connection = DatabaseConnection.open()) {
            try (var statement = connection.createStatement();
                 var rows = statement.executeQuery("SELECT DATABASE(), CURRENT_USER()")) {
                assertTrue(rows.next());
                assertEquals("food_management_test", rows.getString(1));
                assertTrue(rows.getString(2).startsWith("food_test@"));
            }
            var a = accounts.findByUsername("admin").orElseThrow().user();
            var s = accounts.findByUsername("nhanvien1").orElseThrow().user();
            admin = new UserSession(a.id(), a.username(), a.fullName(), RoleCode.ADMIN);
            staff = new UserSession(s.id(), s.username(), s.fullName(), RoleCode.STAFF);
            String prefix = "day8_" + UUID.randomUUID().toString().substring(0, 8);
            name = "Phở thử " + prefix;
            connection.setAutoCommit(false);
            try {
                category = insert(connection, "INSERT INTO categories(name,is_active) VALUES(?,TRUE)", prefix);
                LocalDateTime now = LocalDateTime.now();
                promotion = insert(connection, "INSERT INTO promotions(name,discount_percent,starts_at,ends_at,is_active) VALUES(?,?,?,?,TRUE)",
                        prefix, money(10), now.minusDays(1), now.plusDays(1));
                table = insert(connection, "INSERT INTO restaurant_tables(table_name,capacity,is_active) VALUES(?,4,TRUE)", prefix);
                food = insert(connection, "INSERT INTO foods(category_id,promotion_id,name,price,is_available) VALUES(?,?,?,?,TRUE)",
                        category, promotion, name, money(10000));
                connection.commit();
                committed = true;
            } catch (Exception failure) {
                connection.rollback();
                throw failure;
            }
        }
        use(admin);
    }

    @Test void cashTransferHistoryAndDashboardsStayConsistent() throws Exception {
        LocalDate day = LocalDate.now(StatisticsService.BUSINESS_ZONE);
        var period = new StatisticsPeriod(day, day);
        var initial = statistics.report(period, StatisticsGranularity.DAY, 100);
        var initialDashboard = assertInstanceOf(DashboardData.Admin.class, dashboard.load());
        var initialOperations = initialDashboard.operations();
        long initialHistory = history.search(InvoiceHistoryFilter.defaults()).totalCount();

        use(staff);
        var order = pos.openOrCreateForTable(table);
        var line = pos.addFoodToOpenOrder(order.id(), food, 2);
        pos.changeDetailQuantity(order.id(), line.id(), 1);
        pos.updateDetailNote(order.id(), line.id(), "Ít hành");
        var occupied = assertInstanceOf(DashboardData.Staff.class, dashboard.load()).operations();
        assertEquals(initialOperations.openOrders() + 1, occupied.openOrders());
        assertEquals(initialOperations.occupiedTables() + 1, occupied.occupiedTables());
        assertEquals(initialOperations.availableTables() - 1, occupied.availableTables());
        assertThrows(SecurityException.class, () -> statistics.report(period, StatisticsGranularity.DAY));
        var quote = payments.quoteOrder(order.id());
        assertEquals(money(30000), quote.subtotal());
        assertEquals(money(3000), quote.discountAmount());
        assertEquals(money(27000), quote.totalAmount());
        assertThrows(InvoicePaymentException.class, () ->
                payments.pay(new PaymentRequest(order.id(), PaymentMethod.CASH, money(26000), quote)));
        use(admin);
        assertEquals(initial.overview(), statistics.report(period, StatisticsGranularity.DAY, 100).overview());
        assertEquals(initialHistory, history.search(InvoiceHistoryFilter.defaults()).totalCount());

        use(staff);
        var cashRequest = new PaymentRequest(order.id(), PaymentMethod.CASH, money(50000), quote);
        var cash = payments.pay(cashRequest);
        assertEquals(money(23000), cash.invoice().changeAmount());
        assertEquals(money(27000), cash.invoice().totalAmount());
        assertEquals(OrderStatus.PAID, orders.findById(order.id()).orElseThrow().status());
        assertFalse(new RestaurantTableDao().hasOpenOrder(table));
        assertThrows(InvoicePaymentException.class, () -> payments.pay(cashRequest));
        assertEquals(cash, history.findById(cash.invoice().id()).orElseThrow().details());
        assertEquals("Ít hành", cash.lines().getFirst().note());
        assertEquals(1, history.search(new InvoiceHistoryFilter(cash.invoice().invoiceNumber(),
                day, day, "CASH", 0, 20)).totalCount());
        assertEquals(initialOperations, dashboard.load().operations());

        use(admin);
        var afterCash = statistics.report(period, StatisticsGranularity.DAY, 100);
        assertDelta(initial, afterCash, 30000, 3000, 27000, 1, 3, 27000, 0);
        assertEquals(initialHistory + 1, history.search(InvoiceHistoryFilter.defaults()).totalCount());
        var cashDashboard = assertInstanceOf(DashboardData.Admin.class, dashboard.load());
        assertEquals(initialDashboard.today().revenue().add(money(27000)), cashDashboard.today().revenue());
        assertTrue(cashDashboard.recentInvoices().stream().anyMatch(e -> e.invoice().id() == cash.invoice().id()));

        use(staff);
        var second = pos.openOrCreateForTable(table);
        pos.addFoodToOpenOrder(second.id(), food, 4);
        var transferQuote = payments.quoteOrder(second.id());
        var transferRequest = new PaymentRequest(second.id(), PaymentMethod.TRANSFER_SIMULATED,
                null, transferQuote);
        var transfer = payments.pay(transferRequest);
        assertEquals(money(40000), transfer.invoice().subtotal());
        assertEquals(money(4000), transfer.invoice().discountAmount());
        assertEquals(money(36000), transfer.invoice().totalAmount());
        assertEquals(money(0), transfer.invoice().changeAmount());
        assertThrows(InvoicePaymentException.class, () -> payments.pay(transferRequest));
        assertEquals(OrderStatus.PAID, orders.findById(second.id()).orElseThrow().status());
        assertEquals(initialOperations, dashboard.load().operations());

        use(admin);
        var afterTransfer = statistics.report(period, StatisticsGranularity.DAY, 100);
        assertDelta(afterCash, afterTransfer, 40000, 4000, 36000, 1, 4, 0, 36000);
        assertEquals(initialHistory + 2, history.search(InvoiceHistoryFilter.defaults()).totalCount());
        var finalDashboard = assertInstanceOf(DashboardData.Admin.class, dashboard.load());
        assertEquals(initialDashboard.today().revenue().add(money(63000)), finalDashboard.today().revenue());
        assertTrue(finalDashboard.recentInvoices().stream().anyMatch(e -> e.invoice().id() == transfer.invoice().id()));
        var top = afterTransfer.bestSellers().stream().filter(f -> f.foodId() == food).findFirst().orElseThrow();
        assertEquals(new BestSellingFood(food, name, 7, money(70000)), top);

        try (var connection = DatabaseConnection.open();
             var f = connection.prepareStatement("UPDATE foods SET name=?,price=?,is_available=FALSE WHERE id=?");
             var p = connection.prepareStatement("UPDATE promotions SET discount_percent=90,is_active=FALSE WHERE id=?")) {
            connection.setAutoCommit(false);
            try {
                f.setString(1, "Tên mới"); f.setBigDecimal(2, money(12345)); f.setLong(3, food);
                p.setLong(1, promotion);
                assertEquals(1, f.executeUpdate());
                assertEquals(1, p.executeUpdate());
                connection.commit();
            } catch (Exception failure) {
                connection.rollback();
                throw failure;
            }
        }
        assertEquals(cash, history.findById(cash.invoice().id()).orElseThrow().details());
        assertEquals(transfer, history.findById(transfer.invoice().id()).orElseThrow().details());
        assertEquals(afterTransfer, statistics.report(period, StatisticsGranularity.DAY, 100));
        Path pdf = history.exportPdf(cash.invoice().id(), directory.resolve("cash.pdf"));
        assertTrue(Files.size(pdf) > 0);
        try (var document = Loader.loadPDF(pdf.toFile())) {
            String text = new PDFTextStripper().getText(document);
            assertTrue(text.contains(name));
            assertFalse(text.contains("Tên mới"));
        }
        assertThrows(InvoicePdfException.class, () -> history.exportPdf(cash.invoice().id(), pdf));
        use(staff);
        assertEquals(cash, history.findById(cash.invoice().id()).orElseThrow().details());
    }

    private static void assertDelta(StatisticsReport before, StatisticsReport after, int subtotal, int discount,
                                    int revenue, int count, int quantity, int cash, int transfer) {
        var a = before.overview();
        var b = after.overview();
        assertEquals(a.subtotal().add(money(subtotal)), b.subtotal());
        assertEquals(a.discount().add(money(discount)), b.discount());
        assertEquals(a.revenue().add(money(revenue)), b.revenue());
        assertEquals(a.invoiceCount() + count, b.invoiceCount());
        assertEquals(a.quantitySold() + quantity, b.quantitySold());
        for (int i = 0; i < 2; i++) {
            var x = before.payments().get(i);
            var y = after.payments().get(i);
            assertEquals(x.revenue().add(money(i == 0 ? cash : transfer)), y.revenue());
        }
    }

    private void use(UserSession session) { sessions.end(); sessions.start(session); }
    private static BigDecimal money(int amount) { return BigDecimal.valueOf(amount).setScale(2); }

    private static long insert(Connection connection, String sql, Object... values) throws SQLException {
        try (var statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < values.length; i++) statement.setObject(i + 1, values[i]);
            assertEquals(1, statement.executeUpdate());
            try (var keys = statement.getGeneratedKeys()) { assertTrue(keys.next()); return keys.getLong(1); }
        }
    }

    private static void delete(Connection connection, String sql, long id) throws SQLException {
        if (id <= 0) return;
        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.executeUpdate();
        }
    }

    @AfterEach void cleanup() throws Exception {
        if (!committed) return;
        try (var connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try {
                // Only the table and menu rows created by this fixture are eligible for deletion.
                delete(connection, "DELETE FROM invoices WHERE order_id IN (SELECT id FROM orders WHERE table_id=?)", table);
                delete(connection, "DELETE FROM order_details WHERE order_id IN (SELECT id FROM orders WHERE table_id=?)", table);
                delete(connection, "DELETE FROM orders WHERE table_id=?", table);
                delete(connection, "DELETE FROM restaurant_tables WHERE id=?", table);
                delete(connection, "DELETE FROM foods WHERE id=?", food);
                delete(connection, "DELETE FROM promotions WHERE id=?", promotion);
                delete(connection, "DELETE FROM categories WHERE id=?", category);
                connection.commit();
            } catch (Exception failure) {
                connection.rollback();
                throw failure;
            }
        } finally {
            sessions.end();
        }
    }
}
