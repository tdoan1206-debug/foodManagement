package com.foodmanagement.service;

import com.foodmanagement.dao.StatisticsRepository;
import com.foodmanagement.model.*;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class StatisticsServiceTest {
    private final AuthenticationServiceTest.MemoryAccounts accounts =
            new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
    private final SessionManager sessions = new SessionManager();
    private final AtomicInteger calls = new AtomicInteger();
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-31T18:00:00Z"), ZoneOffset.UTC);
    private StatisticsRepository repository = (period, granularity, limit) -> {
        calls.incrementAndGet();
        return new StatisticsReport(period, granularity, RevenueOverview.of(money("10"), money("1"),
                money("9"), 2, 3), List.of(), List.of(), List.of());
    };

    private StatisticsService service() { return new StatisticsService(repository, accounts, sessions, clock); }
    private void admin() { sessions.start(new UserSession(1, "admin", "Admin", RoleCode.ADMIN)); }
    private static BigDecimal money(String value) { return new BigDecimal(value).setScale(2); }

    @Test void permissionsAreRecheckedAndInvalidSessionsAreEnded() throws Exception {
        var period = new StatisticsPeriod(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 1));
        assertThrows(SecurityException.class, () -> service().report(period, StatisticsGranularity.DAY));
        sessions.start(new UserSession(2, "staff", "Staff", RoleCode.STAFF));
        assertThrows(SecurityException.class, () -> service().report(period, StatisticsGranularity.DAY));
        assertTrue(sessions.isAuthenticated());
        sessions.end();
        sessions.start(new UserSession(3, "locked", "Locked", RoleCode.STAFF));
        assertThrows(SecurityException.class, () -> service().report(period, StatisticsGranularity.DAY));
        assertFalse(sessions.isAuthenticated());
        sessions.start(new UserSession(2, "staff", "Staff", RoleCode.ADMIN));
        assertThrows(SecurityException.class, () -> service().report(period, StatisticsGranularity.DAY));
        assertFalse(sessions.isAuthenticated());
        assertEquals(0, calls.get());
        admin();
        assertEquals(2, service().report(period, StatisticsGranularity.DAY).overview().invoiceCount());
        assertEquals(1, calls.get());
    }

    @Test void rejectsInvalidPeriodsGranularityAndLimitsBeforeRepository() {
        admin();
        LocalDate day = LocalDate.of(2026, 1, 1);
        for (StatisticsPeriod period : new StatisticsPeriod[]{null, new StatisticsPeriod(null, day),
                new StatisticsPeriod(day, null), new StatisticsPeriod(day, day.minusDays(1)),
                new StatisticsPeriod(day, day.plusDays(366)), new StatisticsPeriod(LocalDate.MIN, day),
                new StatisticsPeriod(day, LocalDate.MAX)}) {
            assertThrows(BusinessException.class, () -> service().report(period, StatisticsGranularity.DAY));
        }
        var period = new StatisticsPeriod(day, day.plusDays(365));
        assertThrows(BusinessException.class, () -> service().report(period, null));
        assertThrows(BusinessException.class, () -> service().report(period, StatisticsGranularity.DAY, 0));
        assertThrows(BusinessException.class, () -> service().report(period, StatisticsGranularity.DAY, 101));
        assertEquals(0, calls.get());
        assertEquals(366, assertDoesNotThrow(() -> service().report(period, StatisticsGranularity.DAY, 100))
                .revenueSeries().size());
    }

    @Test void fillsDaysMonthsMethodsAndSortsTiesWithoutFloatingPoint() throws Exception {
        admin();
        LocalDate day = LocalDate.of(2025, 12, 1);
        repository = (period, granularity, limit) -> new StatisticsReport(period, granularity,
                RevenueOverview.of(money("10"), money("0"), money("10"), 3, 4),
                List.of(new RevenuePoint(day, money("10"), 3)),
                List.of(new PaymentStatistics(PaymentMethod.CASH, 3, money("10"))),
                List.of(new BestSellingFood(4, "D", 2, money("5")),
                        new BestSellingFood(3, "C", 2, money("5")),
                        new BestSellingFood(5, "E", 2, money("6")),
                        new BestSellingFood(1, "A", 3, money("1"))));
        var report = service().report(new StatisticsPeriod(day.plusDays(3), LocalDate.of(2026, 2, 2)),
                StatisticsGranularity.MONTH, 3);
        assertEquals(List.of(day, day.plusMonths(1), day.plusMonths(2)), report.revenueSeries().stream()
                .map(RevenuePoint::date).toList());
        assertEquals(money("0"), report.revenueSeries().get(1).revenue());
        assertEquals(PaymentStatistics.zero(PaymentMethod.TRANSFER_SIMULATED), report.payments().get(1));
        assertEquals(List.of(1L, 5L, 3L), report.bestSellers().stream().map(BestSellingFood::foodId).toList());
        assertEquals(money("3.33"), report.overview().averageInvoice());
        assertEquals(money("0.01"), RevenueOverview.of(money("0.01"), money("0"), money("0.01"), 2, 1).averageInvoice());
        assertEquals(money("0"), RevenueOverview.of(money("0"), money("0"), money("0"), 0, 0).averageInvoice());
        assertThrows(UnsupportedOperationException.class, () -> report.revenueSeries().clear());
    }

    @Test void businessClockAndRepositoryErrorsArePreserved() throws Exception {
        admin();
        var today = service().today(StatisticsGranularity.DAY, 5);
        assertEquals(new StatisticsPeriod(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 1)), today.period());
        assertEquals(new StatisticsPeriod(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31)),
                service().currentMonth(StatisticsGranularity.DAY, 5).period());
        SQLException failure = new SQLException("database unavailable", "08001");
        repository = (period, granularity, limit) -> { throw failure; };
        assertSame(failure, assertThrows(SQLException.class, () -> service().today(StatisticsGranularity.DAY, 5)));
        assertTrue(sessions.isAuthenticated());
    }
}
