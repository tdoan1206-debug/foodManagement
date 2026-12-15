package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.config.TestDatabaseSettings;
import com.foodmanagement.model.*;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import com.foodmanagement.service.StatisticsService;
import org.junit.jupiter.api.*;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class StatisticsIntegrationTest {
    private Connection fixture;
    private boolean committed;
    private long category, promotion, table, admin, staff;
    private final List<Long> foods = new ArrayList<>();
    private final List<Long> orders = new ArrayList<>();
    private String prefix;
    private StatisticsService service;
    private final SessionManager sessions = new SessionManager();
    private final LocalDate first = LocalDate.of(2040, 12, 31);

    @BeforeEach void prepare() throws Exception {
        Assumptions.assumeTrue(Boolean.getBoolean("foodmanagement.integrationTest"));
        assertTrue(TestDatabaseSettings.isConfigured());
        fixture = DatabaseConnection.open();
        try (var statement = fixture.createStatement(); var rows = statement.executeQuery("SELECT DATABASE(), CURRENT_USER()")) {
            assertTrue(rows.next());
            assertEquals("food_management_test", rows.getString(1));
            assertTrue(rows.getString(2).startsWith("food_test@"), "Statistics fixtures require food_test.");
        }
        fixture.setAutoCommit(false);
        prefix = "stat_" + UUID.randomUUID().toString().substring(0, 8);
        UserAccountDao accounts = new UserAccountDao();
        admin = accounts.findByUsername("admin").orElseThrow().user().id();
        staff = accounts.findByUsername("nhanvien1").orElseThrow().user().id();
        sessions.start(new UserSession(admin, "admin", "Admin", RoleCode.ADMIN));
        service = new StatisticsService(new StatisticsDao(), accounts, sessions);
        try {
            category = insert("INSERT INTO categories(name,is_active) VALUES(?,TRUE)", prefix);
            promotion = insert("INSERT INTO promotions(name,discount_percent,starts_at,ends_at,is_active) VALUES(?,10,'2030-01-01','2090-01-01',TRUE)", prefix);
            table = insert("INSERT INTO restaurant_tables(table_name,capacity,is_active) VALUES(?,4,TRUE)", prefix);
            for (String name : List.of("A", "B", "C", "D")) {
                foods.add(insert("INSERT INTO foods(category_id,promotion_id,name,price,is_available) VALUES(?,?,?,?,TRUE)",
                        category, promotion, prefix + name, money(999)));
            }
            add(first.atStartOfDay(), "PAID", "CASH", 50, 5, 50,
                    line(0, "A cũ", 2, 10), line(1, "B cũ", 3, 10));
            add(first.atTime(23, 59, 59), "PAID", "TRANSFER_SIMULATED", 90, 45, 45,
                    line(0, "A giữa", 3, 10), line(2, "C", 3, 10), line(3, "D", 3, 10));
            add(first.plusDays(1).atStartOfDay(), "PAID", "CASH", 20, 0, 80, line(1, "B mới", 4, 5));
            add(first.plusDays(2).atStartOfDay(), "PAID", "TRANSFER_SIMULATED", 20, 0, 20, line(0, "A mới", 2, 10));
            add(first.plusDays(3).atStartOfDay(), "PAID", "CASH", 10, 0, 10, line(0, "Ngoài kỳ", 1, 10));
            add(first.atTime(10, 0), "OPEN", "CASH", 100, 0, 100, line(0, "OPEN", 10, 10));
            add(first.atTime(11, 0), "CANCELLED", "CASH", 100, 0, 100, line(0, "CANCELLED", 10, 10));
            add(first.atTime(12, 0), "PAID", "CASH", 100, 0, 100, line(0, "Sai tổng", 1, 10));
            add(first.atTime(13, 0), "PAID", "CASH", 100, 0, 100);
            add(first.atTime(14, 0), "PAID", "TRANSFER_SIMULATED", 10, 0, 20, line(0, "Sai chuyển khoản", 1, 10));
            fixture.commit();
            committed = true;
        } catch (Exception failure) {
            fixture.rollback();
            throw failure;
        }
    }

    @Test void aggregatesValidInvoicesAndHistoricalLinesAcrossYearBoundary() throws Exception {
        var period = new StatisticsPeriod(first, first.plusDays(2));
        var report = service.report(period, StatisticsGranularity.DAY, 10);
        assertEquals(new RevenueOverview(money(180), money(50), money(130), 4, money("32.50"), 20), report.overview());
        assertEquals(List.of(new RevenuePoint(first, money(90), 2),
                new RevenuePoint(first.plusDays(1), money(20), 1),
                new RevenuePoint(first.plusDays(2), money(20), 1)), report.revenueSeries());
        assertEquals(List.of(new PaymentStatistics(PaymentMethod.CASH, 2, money(65)),
                new PaymentStatistics(PaymentMethod.TRANSFER_SIMULATED, 2, money(65))), report.payments());
        assertEquals(List.of(new BestSellingFood(foods.get(0), "A mới", 7, money(70)),
                new BestSellingFood(foods.get(1), "B mới", 7, money(50)),
                new BestSellingFood(foods.get(2), "C", 3, money(30)),
                new BestSellingFood(foods.get(3), "D", 3, money(30))), report.bestSellers());
        assertEquals(report, service.report(period, StatisticsGranularity.DAY, 10));
        assertEquals(2, service.report(period, StatisticsGranularity.DAY, 2).bestSellers().size());
        var monthly = service.report(period, StatisticsGranularity.MONTH);
        assertEquals(List.of(new RevenuePoint(LocalDate.of(2040, 12, 1), money(90), 2),
                new RevenuePoint(LocalDate.of(2041, 1, 1), money(40), 2)), monthly.revenueSeries());
        assertEquals(1, service.report(new StatisticsPeriod(first.plusDays(3), first.plusDays(3)),
                StatisticsGranularity.DAY).overview().invoiceCount());

        try (var food = fixture.prepareStatement("UPDATE foods SET name=?,price=1234,is_available=FALSE WHERE id=?");
             var promo = fixture.prepareStatement("UPDATE promotions SET discount_percent=90,is_active=FALSE WHERE id=?")) {
            food.setString(1, prefix + " renamed");
            food.setLong(2, foods.getFirst());
            assertEquals(1, food.executeUpdate());
            promo.setLong(1, promotion);
            assertEquals(1, promo.executeUpdate());
            fixture.commit();
        }
        assertEquals(report, service.report(period, StatisticsGranularity.DAY, 10));
    }

    @Test void fillsEmptyPeriodsAndMissingPaymentMethodsAndDeniesStaff() throws Exception {
        var empty = service.report(new StatisticsPeriod(first.plusDays(4), first.plusDays(6)), StatisticsGranularity.DAY);
        assertEquals(RevenueOverview.of(money(0), money(0), money(0), 0, 0), empty.overview());
        assertEquals(3, empty.revenueSeries().size());
        assertTrue(empty.revenueSeries().stream().allMatch(p -> p.invoiceCount() == 0 && p.revenue().signum() == 0));
        assertEquals(List.of(PaymentStatistics.zero(PaymentMethod.CASH),
                PaymentStatistics.zero(PaymentMethod.TRANSFER_SIMULATED)), empty.payments());
        assertTrue(empty.bestSellers().isEmpty());
        var cash = service.report(new StatisticsPeriod(first.plusDays(1), first.plusDays(1)), StatisticsGranularity.DAY);
        assertEquals(PaymentStatistics.zero(PaymentMethod.TRANSFER_SIMULATED), cash.payments().get(1));
        sessions.end();
        sessions.start(new UserSession(staff, "staff", "Staff", RoleCode.STAFF));
        assertThrows(SecurityException.class, () -> service.report(new StatisticsPeriod(first, first), StatisticsGranularity.DAY));
    }

    private record Line(long food, String name, int quantity, int price) { }
    private Line line(int index, String name, int quantity, int price) {
        return new Line(foods.get(index), name, quantity, price);
    }
    private void add(LocalDateTime paid, String status, String method, int subtotal, int discount,
                     int received, Line... lines) throws SQLException {
        long order = insert("INSERT INTO orders(table_id,created_by,status,opened_at,closed_at) VALUES(?,?,?,?,?)",
                table, staff, status, paid.minusDays(20), status.equals("OPEN") ? null : paid);
        orders.add(order);
        for (Line line : lines) {
            insert("INSERT INTO order_details(order_id,food_id,food_name_snapshot,quantity,unit_price) VALUES(?,?,?,?,?)",
                    order, line.food(), line.name(), line.quantity(), money(line.price()));
        }
        int total = subtotal - discount;
        insert("INSERT INTO invoices(invoice_number,order_id,settled_by,subtotal,discount_amount,total_amount,"
                        + "amount_received,change_amount,payment_method,paid_at) VALUES(?,?,?,?,?,?,?,?,?,?)",
                prefix + "-" + order, order, admin, money(subtotal), money(discount), money(total),
                money(received), money(received - total), method, paid);
    }
    private static BigDecimal money(Object value) { return new BigDecimal(value.toString()).setScale(2); }
    private long insert(String sql, Object... values) throws SQLException {
        try (PreparedStatement statement = fixture.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < values.length; i++) statement.setObject(i + 1, values[i]);
            assertEquals(1, statement.executeUpdate());
            try (ResultSet keys = statement.getGeneratedKeys()) {
                assertTrue(keys.next());
                return keys.getLong(1);
            }
        }
    }
    private void delete(String sql, long id) throws SQLException {
        try (PreparedStatement statement = fixture.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.executeUpdate();
        }
    }

    @AfterEach void cleanup() throws Exception {
        if (fixture == null) return;
        try (Connection connection = fixture) {
            if (!committed) {
                if (!fixture.getAutoCommit()) fixture.rollback();
                return;
            }
            try {
                for (long order : orders) {
                    delete("DELETE FROM invoices WHERE order_id=?", order);
                    delete("DELETE FROM order_details WHERE order_id=?", order);
                    delete("DELETE FROM orders WHERE id=?", order);
                }
                delete("DELETE FROM restaurant_tables WHERE id=?", table);
                for (long food : foods) delete("DELETE FROM foods WHERE id=?", food);
                delete("DELETE FROM promotions WHERE id=?", promotion);
                delete("DELETE FROM categories WHERE id=?", category);
                fixture.commit();
            } catch (Exception failure) {
                fixture.rollback();
                throw failure;
            }
        }
    }
}
