package com.foodmanagement.service;

import com.foodmanagement.dao.AccountRepository;
import com.foodmanagement.dao.DashboardRepository;
import com.foodmanagement.model.*;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;

import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Loads only the data authorized for the current role. */
public final class DashboardService {
    private final DashboardRepository operations;
    private final InvoiceHistoryService history;
    private final StatisticsService statistics;
    private final AccountRepository accounts;
    private final SessionManager sessions;
    private final Clock clock;

    public DashboardService(DashboardRepository operations, InvoiceHistoryService history, StatisticsService statistics,
                            AccountRepository accounts, SessionManager sessions) {
        this(operations, history, statistics, accounts, sessions, Clock.system(StatisticsService.BUSINESS_ZONE));
    }

    public DashboardService(DashboardRepository operations, InvoiceHistoryService history, StatisticsService statistics,
                            AccountRepository accounts, SessionManager sessions, Clock clock) {
        this.operations = Objects.requireNonNull(operations);
        this.history = Objects.requireNonNull(history);
        this.statistics = Objects.requireNonNull(statistics);
        this.accounts = Objects.requireNonNull(accounts);
        this.sessions = Objects.requireNonNull(sessions);
        this.clock = Objects.requireNonNull(clock).withZone(StatisticsService.BUSINESS_ZONE);
    }

    public DashboardData load() throws SQLException {
        return load(sessions.requireSession());
    }

    /** Rejects work queued for an earlier login before reading any dashboard data. */
    public DashboardData load(UserSession expected) throws SQLException {
        if (sessions.current().orElse(null) != expected) throw changedSession();
        var session = SalesAccess.require(accounts, sessions);
        if (session != expected) throw changedSession();
        LocalDate today = LocalDate.now(clock);
        var service = operations.operations();
        var recent = history.search(new InvoiceHistoryFilter(null, null, null, null, 0, 5)).entries();
        DashboardData result;
        if (session.role() == RoleCode.ADMIN) {
            LocalDate monthStart = today.withDayOfMonth(1);
            var month = statistics.report(new StatisticsPeriod(monthStart,
                    today.withDayOfMonth(today.lengthOfMonth())), StatisticsGranularity.DAY);
            LocalDate weekStart = today.minusDays(6);
            List<RevenuePoint> week = new ArrayList<>(7);
            if (weekStart.isBefore(monthStart)) {
                var previous = statistics.report(new StatisticsPeriod(weekStart, monthStart.minusDays(1)),
                        StatisticsGranularity.DAY);
                week.addAll(previous.revenueSeries());
            }
            for (LocalDate day = weekStart.isBefore(monthStart) ? monthStart : weekStart;
                 !day.isAfter(today); day = day.plusDays(1)) {
                week.add(month.revenueSeries().get(day.getDayOfMonth() - 1));
            }
            result = new DashboardData.Admin(today, service, recent, week.getLast(),
                    month.overview(), week, month.bestSellers());
        } else {
            result = new DashboardData.Staff(today, service, recent);
        }
        if (sessions.current().orElse(null) != session) {
            throw changedSession();
        }
        return result;
    }

    private static SecurityException changedSession() {
        return new SecurityException("Phiên đăng nhập đã thay đổi. Vui lòng đăng nhập lại.");
    }
}
