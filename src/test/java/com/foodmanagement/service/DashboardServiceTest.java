package com.foodmanagement.service;

import com.foodmanagement.model.*;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.support.DashboardFixture;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class DashboardServiceTest {
    @Test void adminUsesWeekMonthAndFiveMostRecent() throws Exception {
        var f = new DashboardFixture();
        f.start(RoleCode.ADMIN);
        var data = assertInstanceOf(DashboardData.Admin.class, f.dashboard.load());
        assertEquals(f.today, data.date());
        assertEquals(new DashboardOperations(5, 4, 3, 4, 0), data.operations());
        assertEquals(7, data.week().size());
        assertEquals(f.today.minusDays(6), data.week().getFirst().date());
        assertEquals(f.today, data.today().date());
        assertEquals(2, data.today().invoiceCount());
        assertEquals(1, data.bestSellers().size());
        assertEquals(1, f.statisticsCalls.get());
        assertEquals(new StatisticsPeriod(f.today.withDayOfMonth(1), f.today.withDayOfMonth(31)), f.periods.getFirst());
        assertEquals(0, f.lastHistory.pageIndex());
        assertEquals(5, f.lastHistory.pageSize());
        assertEquals(1, data.recentInvoices().size());
    }

    @Test void weekAcrossMonthBoundaryUsesMonthSnapshotForOverlappingDays() throws Exception {
        var f = new DashboardFixture();
        f.start(RoleCode.ADMIN);
        var clock = Clock.fixed(Instant.parse("2026-12-03T02:00:00Z"), ZoneOffset.UTC);
        var periods = new java.util.ArrayList<StatisticsPeriod>();
        var statistics = new StatisticsService((period, granularity, limit) -> {
            periods.add(period);
            boolean current = period.start().getDayOfMonth() == 1;
            var value = BigDecimal.valueOf(current ? 20 : 10).setScale(2);
            return new StatisticsReport(period, granularity, RevenueOverview.of(value, BigDecimal.ZERO, value, 1, 1),
                    List.of(new RevenuePoint(current ? LocalDate.of(2026, 12, 3) : period.end(), value, 1)),
                    List.of(), List.of());
        }, f.accounts, f.sessions, clock);
        var service = new DashboardService(() -> new DashboardOperations(0, 0, 0, 0, 0),
                f.history, statistics, f.accounts, f.sessions, clock);
        var data = assertInstanceOf(DashboardData.Admin.class, service.load());
        assertEquals(7, data.week().size());
        assertEquals(LocalDate.of(2026, 11, 27), data.week().getFirst().date());
        assertEquals(new BigDecimal("10.00"), data.week().get(3).revenue());
        assertEquals(new BigDecimal("20.00"), data.today().revenue());
        assertEquals(data.month().revenue(), data.today().revenue());
        assertEquals(List.of(new StatisticsPeriod(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)),
                new StatisticsPeriod(LocalDate.of(2026, 11, 27), LocalDate.of(2026, 11, 30))), periods);
    }

    @Test void staffNeverLoadsBusinessStatistics() throws Exception {
        var f = new DashboardFixture();
        f.start(RoleCode.STAFF);
        var data = assertInstanceOf(DashboardData.Staff.class, f.dashboard.load());
        assertEquals(4, data.operations().openOrders());
        assertEquals(1, data.recentInvoices().size());
        assertEquals(0, f.statisticsCalls.get());
        assertEquals(1, f.historyCalls.get());
        assertEquals(5, f.lastHistory.pageSize());
    }

    @Test void expiredDisabledAndChangedRolesAreRejectedBeforeDataReads() {
        var f = new DashboardFixture();
        assertThrows(SecurityException.class, () -> f.dashboard.load());
        f.start(RoleCode.ADMIN);
        f.active = false;
        assertThrows(SecurityException.class, () -> f.dashboard.load());
        assertFalse(f.sessions.isAuthenticated());
        f.active = true;
        f.start(RoleCode.ADMIN);
        f.adminRole = "STAFF";
        assertThrows(SecurityException.class, () -> f.dashboard.load());
        assertFalse(f.sessions.isAuthenticated());
        assertEquals(0, f.operationsCalls.get());
        assertEquals(0, f.historyCalls.get());
        assertEquals(0, f.statisticsCalls.get());
    }

    @Test void emptyAndRepositoryFailuresArePropagated() throws Exception {
        var f = new DashboardFixture();
        f.start(RoleCode.ADMIN);
        f.empty = true;
        var data = assertInstanceOf(DashboardData.Admin.class, f.dashboard.load());
        assertEquals(0, data.today().revenue().signum());
        assertEquals(7, data.week().size());
        assertTrue(data.bestSellers().isEmpty());
        assertTrue(data.recentInvoices().isEmpty());
        f.failure = new SQLException("unavailable", "08001");
        assertThrows(SQLException.class, () -> f.dashboard.load());
    }

    @Test void queuedOrRunningAdminWorkCannotReturnAfterSwitchToStaff() throws Exception {
        var f = new DashboardFixture();
        var admin = f.start(RoleCode.ADMIN);
        f.started = new CountDownLatch(1);
        var started = f.started;
        f.release = new CountDownLatch(1);
        try (var executor = Executors.newSingleThreadExecutor()) {
            var future = executor.submit(() -> f.dashboard.load(admin));
            try {
                assertTrue(started.await(5, TimeUnit.SECONDS));
                f.sessions.end();
                f.start(RoleCode.STAFF);
            } finally { f.release.countDown(); }
            assertInstanceOf(SecurityException.class, assertThrows(ExecutionException.class, future::get).getCause());
        }
        assertEquals(0, f.statisticsCalls.get());
        assertThrows(SecurityException.class, () -> f.dashboard.load(admin));
    }
}
