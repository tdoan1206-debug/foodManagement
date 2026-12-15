package com.foodmanagement.support;

import com.foodmanagement.dao.*;
import com.foodmanagement.model.*;
import com.foodmanagement.security.*;
import com.foodmanagement.service.*;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.*;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** In-memory boundaries for dashboard service and JavaFX tests. */
public final class DashboardFixture {
    public final SessionManager sessions = new SessionManager();
    public final Clock clock = Clock.fixed(Instant.parse("2026-12-15T02:00:00Z"), ZoneOffset.UTC);
    public final LocalDate today = LocalDate.of(2026, 12, 15);
    public final AtomicInteger operationsCalls = new AtomicInteger(), historyCalls = new AtomicInteger(),
            statisticsCalls = new AtomicInteger();
    public final List<StatisticsPeriod> periods = new CopyOnWriteArrayList<>();
    public volatile boolean active = true, empty;
    public volatile String adminRole = "ADMIN";
    public volatile SQLException failure;
    public volatile CountDownLatch started, release;
    public volatile InvoiceHistoryQuery lastHistory;
    public final AccountRepository accounts = proxy(AccountRepository.class, (method, args) -> {
        if (!method.equals("findById")) throw new UnsupportedOperationException(method);
        long id = (long) args[0];
        String role = id == 1 ? adminRole : "STAFF";
        return Optional.of(new UserAccountDetails(new UserAccount(id, id, "test", "hash", "Người kiểm thử",
                active, null), new Role(id, role, role)));
    });
    private final InvoiceRepository invoices = proxy(InvoiceRepository.class, (method, args) -> {
        if (!method.equals("searchPaidHistory")) throw new UnsupportedOperationException(method);
        historyCalls.incrementAndGet();
        lastHistory = (InvoiceHistoryQuery) args[0];
        return new InvoiceHistoryPage(empty ? List.of() : List.of(entry()), empty ? 0 : 1,
                lastHistory.pageIndex(), lastHistory.pageSize());
    });
    private final StatisticsRepository reports = (period, granularity, limit) -> {
        statisticsCalls.incrementAndGet();
        periods.add(period);
        if (empty) return new StatisticsReport(period, granularity, RevenueOverview.of(money(0), money(0), money(0), 0, 0),
                List.of(), List.of(), List.of());
        return new StatisticsReport(period, granularity, RevenueOverview.of(money(1100), money(100), money(1000), 2, 3),
                List.of(new RevenuePoint(today, money(1000), 2)), List.of(),
                List.of(new BestSellingFood(1, "Bánh flan", 3, money(1100))));
    };
    public final StatisticsService statistics = new StatisticsService(reports, accounts, sessions, clock);
    public final InvoiceHistoryService history = new InvoiceHistoryService(invoices, accounts, sessions);
    public final DashboardService dashboard = new DashboardService(() -> {
        operationsCalls.incrementAndGet();
        var signal = started;
        if (signal != null) {
            started = null;
            signal.countDown();
            try {
                if (!release.await(10, TimeUnit.SECONDS)) throw new SQLException("Test timeout");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt(); throw new SQLException(e);
            }
        }
        if (failure != null) { var error = failure; failure = null; throw error; }
        return empty ? new DashboardOperations(0, 0, 0, 0, 0) : new DashboardOperations(5, 4, 3, 4, 0);
    }, history, statistics, accounts, sessions, clock);

    public UserSession start(RoleCode role) {
        var session = new UserSession(role == RoleCode.ADMIN ? 1 : 2, "test", "Người kiểm thử", role);
        sessions.start(session);
        return session;
    }

    private static BigDecimal money(long value) { return BigDecimal.valueOf(value).setScale(2); }
    private static InvoiceHistoryEntry entry() {
        var invoice = new Invoice(8, "INV-8", 8, 1, money(1100), money(100), money(1000),
                money(1000), money(0), PaymentMethod.CASH, LocalDateTime.of(2026, 12, 15, 9, 0));
        return new InvoiceHistoryEntry(invoice, "Bàn 1", "Thu ngân");
    }
    @FunctionalInterface private interface Call { Object invoke(String method, Object[] args) throws Throwable; }
    private static <T> T proxy(Class<T> type, Call call) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (object, method, args) -> call.invoke(method.getName(), args)));
    }
}
