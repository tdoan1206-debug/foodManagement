package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.config.TestDatabaseSettings;
import com.foodmanagement.model.InvoiceHistoryFilter;
import com.foodmanagement.model.InvoiceHistoryPage;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import com.foodmanagement.service.InvoiceHistoryService;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class InvoiceHistoryIntegrationTest {
    private final List<Long> orderIds = new ArrayList<>();
    private final List<Long> invoiceIds = new ArrayList<>();
    private final UserAccountDao accounts = new UserAccountDao();
    private Connection fixture;
    private boolean committed;
    private long categoryId, promotionId, foodId, tableId;
    private long adminId, staffId, otherStaffId;
    private String prefix;
    private InvoiceHistoryService service;
    private final SessionManager sessions = new SessionManager();
    @TempDir Path temporaryDirectory;

    @BeforeEach
    void createFixtures() throws Exception {
        Assumptions.assumeTrue(Boolean.getBoolean("foodmanagement.integrationTest"));
        if (!TestDatabaseSettings.isConfigured()) throw new IllegalStateException("Missing test database configuration.");
        adminId = accounts.findByUsername("admin").orElseThrow().user().id();
        staffId = accounts.findByUsername("nhanvien1").orElseThrow().user().id();
        otherStaffId = accounts.findByUsername("nhanvien2").orElseThrow().user().id();
        sessions.start(new UserSession(staffId, "nhanvien1", "Staff", RoleCode.STAFF));
        service = new InvoiceHistoryService(new InvoiceDao(), accounts, sessions);
        prefix = "H" + UUID.randomUUID().toString().substring(0, 8) + "_%!";
        fixture = DatabaseConnection.open();
        fixture.setAutoCommit(false);
        try {
            categoryId = insert("INSERT INTO categories(name,is_active) VALUES(?,TRUE)", prefix + " category");
            promotionId = insert("INSERT INTO promotions(name,discount_percent,starts_at,ends_at,is_active) "
                    + "VALUES(?,?,?, ?,TRUE)", prefix + " promotion", new BigDecimal("10.00"),
                    LocalDateTime.of(2020, 1, 1, 0, 0), LocalDateTime.of(2099, 1, 1, 0, 0));
            foodId = insert("INSERT INTO foods(category_id,promotion_id,name,price,is_available) VALUES(?,?,?,?,TRUE)",
                    categoryId, promotionId, prefix + " món", new BigDecimal("100.00"));
            tableId = insert("INSERT INTO restaurant_tables(table_name,capacity,is_active) VALUES(?,4,TRUE)", prefix);
            LocalDateTime day = LocalDate.of(2026, 12, 15).atStartOfDay();
            addOrder(prefix + "-1", day, "PAID", "CASH");
            addOrder(prefix + "-2", day.plusHours(12), "PAID", "TRANSFER_SIMULATED");
            addOrder(prefix + "-3", day.plusHours(12), "PAID", "CASH");
            addOrder(prefix + "-4", day.plusDays(1).minusSeconds(1), "PAID", "CASH");
            addOrder(prefix + "-5", day.plusDays(1), "PAID", "TRANSFER_SIMULATED");
            addOrder(prefix + "-open", day, "OPEN", "CASH");
            addOrder(prefix + "-cancel", day, "CANCELLED", "CASH");
            addOrder(prefix.replace("_", "X").replace("%", "Y").replace("!", "Z") + "-decoy",
                    day, "PAID", "CASH");
            fixture.commit();
            committed = true;
        } catch (Exception failure) {
            fixture.rollback();
            throw failure;
        }
    }

    private void addOrder(String number, LocalDateTime time, String status, String method) throws Exception {
        long order = insert("INSERT INTO orders(table_id,created_by,status,opened_at,closed_at) VALUES(?,?,?,?,?)",
                tableId, otherStaffId, status, time, status.equals("OPEN") ? null : time);
        orderIds.add(order);
        insert("INSERT INTO order_details(order_id,food_id,food_name_snapshot,quantity,unit_price,note) VALUES(?,?,?,?,?,?)",
                order, foodId, "Món lịch sử", 2, new BigDecimal("100.00"), "Ít cay");
        boolean cash = method.equals("CASH");
        long invoice = insert("INSERT INTO invoices(invoice_number,order_id,settled_by,subtotal,discount_amount,"
                        + "total_amount,amount_received,change_amount,payment_method,paid_at) VALUES(?,?,?,?,?,?,?,?,?,?)",
                number, order, otherStaffId, new BigDecimal("200.00"), new BigDecimal("20.00"),
                new BigDecimal("180.00"), new BigDecimal(cash ? "200.00" : "180.00"),
                new BigDecimal(cash ? "20.00" : "0.00"), method, time);
        invoiceIds.add(invoice);
    }

    @Test
    void filtersPaidOrdersLiteralSearchDatesMethodsAndStablePages() throws Exception {
        LocalDate day = LocalDate.of(2026, 12, 15);
        InvoiceHistoryPage all = search(null, null, null, 0, 100);
        assertEquals(5, all.totalCount());
        assertEquals(List.of(invoiceIds.get(4), invoiceIds.get(3), invoiceIds.get(2), invoiceIds.get(1), invoiceIds.get(0)),
                all.entries().stream().map(e -> e.invoice().id()).toList());
        assertEquals(4, search(day, day, null, 0, 20).totalCount());
        assertEquals(3, search(day, day, "CASH", 0, 20).totalCount());
        assertEquals(1, search(day, day, "TRANSFER_SIMULATED", 0, 20).totalCount());
        assertEquals(0, search(day.minusDays(2), day.minusDays(1), null, 0, 20).totalCount());
        List<Long> pages = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
            var result = search(null, null, null, page, 2);
            assertEquals(5, result.totalCount());
            result.entries().forEach(e -> pages.add(e.invoice().id()));
        }
        assertEquals(all.entries().stream().map(e -> e.invoice().id()).toList(), pages);
        assertTrue(search(null, null, null, 3, 2).entries().isEmpty());
        assertTrue(service.findById(invoiceIds.get(5)).isEmpty());
        assertTrue(service.findById(invoiceIds.get(6)).isEmpty());
        assertTrue(service.findById(Long.MAX_VALUE).isEmpty());
    }

    @Test
    void staffAndAdminReadHistoricalSnapshotsAndExportWithoutChangingInvoice() throws Exception {
        long invoice = invoiceIds.getFirst();
        var original = service.findById(invoice).orElseThrow();
        assertEquals(otherStaffId, original.details().invoice().settledBy());
        assertEquals("Món lịch sử", original.details().lines().getFirst().foodNameSnapshot());
        assertEquals(new BigDecimal("200.00"), original.details().lines().getFirst().lineTotal());
        assertEquals("Ít cay", original.details().lines().getFirst().note());
        try (PreparedStatement food = fixture.prepareStatement(
                "UPDATE foods SET name=?,price=?,is_available=FALSE WHERE id=?");
             PreparedStatement promotion = fixture.prepareStatement("UPDATE promotions SET discount_percent=? WHERE id=?")) {
            food.setString(1, prefix + " changed");
            food.setBigDecimal(2, new BigDecimal("999.00"));
            food.setLong(3, foodId);
            assertEquals(1, food.executeUpdate());
            promotion.setBigDecimal(1, new BigDecimal("50.00"));
            promotion.setLong(2, promotionId);
            assertEquals(1, promotion.executeUpdate());
        }
        fixture.commit();
        assertEquals(original, service.findById(invoice).orElseThrow());
        sessions.end();
        sessions.start(new UserSession(adminId, "admin", "Admin", RoleCode.ADMIN));
        assertEquals(original, service.findById(invoice).orElseThrow());
        Path pdf = service.exportPdf(invoice, temporaryDirectory.resolve("history.pdf"));
        try (var document = Loader.loadPDF(pdf.toFile())) {
            String text = new PDFTextStripper().getText(document);
            assertTrue(text.contains("Món lịch sử"));
            assertTrue(text.contains("180 ₫"));
            assertFalse(text.contains("changed"));
        }
        assertEquals(original, service.findById(invoice).orElseThrow());
        assertEquals(5, search(null, null, null, 0, 20).totalCount());
    }

    private InvoiceHistoryPage search(LocalDate start, LocalDate end, String method, int page, int size) throws Exception {
        return service.search(new InvoiceHistoryFilter("  " + prefix + "  ", start, end, method, page, size));
    }

    private long insert(String sql, Object... values) throws Exception {
        try (PreparedStatement statement = fixture.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < values.length; i++) statement.setObject(i + 1, values[i]);
            assertEquals(1, statement.executeUpdate());
            try (var keys = statement.getGeneratedKeys()) {
                assertTrue(keys.next());
                return keys.getLong(1);
            }
        }
    }

    @AfterEach
    void removeOnlyCreatedFixtures() throws Exception {
        if (fixture == null) return;
        try (Connection connection = fixture) {
            if (!committed) { fixture.rollback(); return; }
            try {
                for (long order : orderIds) {
                    delete("DELETE FROM invoices WHERE order_id=?", order);
                    delete("DELETE FROM order_details WHERE order_id=?", order);
                    delete("DELETE FROM orders WHERE id=?", order);
                }
                delete("DELETE FROM restaurant_tables WHERE id=?", tableId);
                delete("DELETE FROM foods WHERE id=?", foodId);
                delete("DELETE FROM promotions WHERE id=?", promotionId);
                delete("DELETE FROM categories WHERE id=?", categoryId);
                fixture.commit();
            } catch (Exception failure) {
                fixture.rollback();
                throw failure;
            }
        }
    }

    private void delete(String sql, long id) throws Exception {
        try (PreparedStatement statement = fixture.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.executeUpdate();
        }
    }
}
