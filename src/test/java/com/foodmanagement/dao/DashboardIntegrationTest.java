package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.config.TestDatabaseSettings;
import com.foodmanagement.model.*;
import com.foodmanagement.security.*;
import com.foodmanagement.service.*;
import org.junit.jupiter.api.*;

import static org.junit.jupiter.api.Assertions.*;

class DashboardIntegrationTest {
    @BeforeEach void requireTestDatabase() throws Exception {
        Assumptions.assumeTrue(Boolean.getBoolean("foodmanagement.integrationTest"));
        assertTrue(TestDatabaseSettings.isConfigured());
        try (var c = DatabaseConnection.open(); var s = c.createStatement();
             var r = s.executeQuery("SELECT DATABASE(), CURRENT_USER()")) {
            assertTrue(r.next());
            assertEquals("food_management_test", r.getString(1));
            assertTrue(r.getString(2).startsWith("food_test@"));
        }
    }

    @Test void operationsMatchTableRulesAndIndependentOpenOrderCount() throws Exception {
        var tables = new RestaurantTableDao().findAll();
        var ops = new DashboardDao().operations();
        assertEquals(tables.stream().filter(t -> t.serviceStatus() == RestaurantTableStatus.AVAILABLE).count(),
                ops.availableTables());
        assertEquals(tables.stream().filter(t -> t.serviceStatus() == RestaurantTableStatus.OCCUPIED).count(),
                ops.occupiedTables());
        assertEquals(tables.stream().filter(t -> t.serviceStatus() == RestaurantTableStatus.INACTIVE).count(),
                ops.inactiveTables());
        assertEquals(tables.stream().filter(RestaurantTable::hasInactiveOpenOrder).count(),
                ops.inactiveTablesWithOpenOrders());
        try (var c = DatabaseConnection.open(); var s = c.createStatement();
             var r = s.executeQuery("SELECT COUNT(*) FROM orders WHERE status='OPEN'")) {
            assertTrue(r.next());
            assertEquals(r.getLong(1), ops.openOrders());
        }
    }

    @Test void realServicesReturnAuthorizedDashboardAndRecentHistory() throws Exception {
        var accounts = new UserAccountDao();
        var sessions = new SessionManager();
        var admin = accounts.findByUsername("admin").orElseThrow().user();
        var staff = accounts.findByUsername("nhanvien1").orElseThrow().user();
        var history = new InvoiceHistoryService(new InvoiceDao(), accounts, sessions);
        var statistics = new StatisticsService(new StatisticsDao(), accounts, sessions);
        var dashboard = new DashboardService(new DashboardDao(), history, statistics, accounts, sessions);
        sessions.start(new UserSession(admin.id(), admin.username(), admin.fullName(), RoleCode.ADMIN));
        var data = assertInstanceOf(DashboardData.Admin.class, dashboard.load());
        assertEquals(7, data.week().size());
        assertEquals(statistics.today(StatisticsGranularity.DAY, 5).overview().revenue(), data.today().revenue());
        assertEquals(statistics.currentMonth(StatisticsGranularity.DAY, 5).bestSellers(), data.bestSellers());
        assertEquals(history.search(new InvoiceHistoryFilter(null, null, null, null, 0, 5)).entries(),
                data.recentInvoices());
        assertTrue(data.recentInvoices().size() <= 5);
        sessions.end();
        sessions.start(new UserSession(staff.id(), staff.username(), staff.fullName(), RoleCode.STAFF));
        var staffData = assertInstanceOf(DashboardData.Staff.class, dashboard.load());
        assertEquals(data.operations(), staffData.operations());
        assertEquals(data.recentInvoices(), staffData.recentInvoices());
        assertThrows(SecurityException.class, () -> statistics.today(StatisticsGranularity.DAY, 5));
    }
}
