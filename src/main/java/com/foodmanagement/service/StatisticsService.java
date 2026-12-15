package com.foodmanagement.service;

import com.foodmanagement.dao.AccountRepository;
import com.foodmanagement.dao.StatisticsRepository;
import com.foodmanagement.model.*;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;

import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** Authorized revenue reporting using Vietnam-local inclusive business dates. */
public final class StatisticsService {
    public static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    public static final int DEFAULT_TOP = 5;
    public static final int MAX_TOP = 100;
    public static final int MAX_DAYS = 366;
    private static final LocalDate MIN_DATE = LocalDate.of(1000, 1, 1);
    private static final LocalDate MAX_END = LocalDate.of(9999, 12, 30);
    private final StatisticsRepository statistics;
    private final AccountRepository accounts;
    private final SessionManager sessions;
    private final Clock clock;

    public StatisticsService(StatisticsRepository statistics, AccountRepository accounts, SessionManager sessions) {
        this(statistics, accounts, sessions, Clock.system(BUSINESS_ZONE));
    }

    public StatisticsService(StatisticsRepository statistics, AccountRepository accounts, SessionManager sessions,
                             Clock clock) {
        this.statistics = Objects.requireNonNull(statistics);
        this.accounts = Objects.requireNonNull(accounts);
        this.sessions = Objects.requireNonNull(sessions);
        this.clock = Objects.requireNonNull(clock).withZone(BUSINESS_ZONE);
    }

    public StatisticsReport today(StatisticsGranularity granularity, int topLimit) throws SQLException {
        LocalDate today = LocalDate.now(clock);
        return report(new StatisticsPeriod(today, today), granularity, topLimit);
    }

    public StatisticsReport currentMonth(StatisticsGranularity granularity, int topLimit) throws SQLException {
        LocalDate today = LocalDate.now(clock);
        return report(new StatisticsPeriod(today.withDayOfMonth(1), today.withDayOfMonth(today.lengthOfMonth())),
                granularity, topLimit);
    }

    public StatisticsReport report(StatisticsPeriod period, StatisticsGranularity granularity) throws SQLException {
        return report(period, granularity, DEFAULT_TOP);
    }

    public StatisticsReport report(StatisticsPeriod period, StatisticsGranularity granularity, int topLimit)
            throws SQLException {
        requireAdmin();
        validate(period, granularity, topLimit);
        StatisticsReport raw = statistics.load(period, granularity, topLimit);
        Map<LocalDate, RevenuePoint> points = new HashMap<>();
        for (RevenuePoint point : raw.revenueSeries()) points.put(point.date(), point);
        List<RevenuePoint> series = new ArrayList<>();
        LocalDate cursor = granularity == StatisticsGranularity.MONTH ? period.start().withDayOfMonth(1) : period.start();
        while (!cursor.isAfter(period.end())) {
            series.add(points.getOrDefault(cursor, RevenuePoint.zero(cursor)));
            cursor = granularity == StatisticsGranularity.MONTH ? cursor.plusMonths(1) : cursor.plusDays(1);
        }
        Map<PaymentMethod, PaymentStatistics> payments = new EnumMap<>(PaymentMethod.class);
        for (PaymentStatistics payment : raw.payments()) payments.put(payment.method(), payment);
        List<PaymentStatistics> methods = Arrays.stream(PaymentMethod.values())
                .map(method -> payments.getOrDefault(method, PaymentStatistics.zero(method))).toList();
        List<BestSellingFood> top = raw.bestSellers().stream()
                .sorted(Comparator.comparingLong(BestSellingFood::quantity).reversed()
                        .thenComparing(BestSellingFood::grossSales, Comparator.reverseOrder())
                        .thenComparingLong(BestSellingFood::foodId))
                .limit(topLimit).toList();
        return new StatisticsReport(period, granularity, raw.overview(), series, methods, top);
    }

    private void requireAdmin() throws SQLException {
        var session = sessions.requireSession();
        var current = accounts.findById(session.accountId()).orElse(null);
        if (current == null || !current.user().active() || !session.role().name().equals(current.role().code())) {
            sessions.endIfCurrent(session);
            throw new SecurityException("Quyền quản trị đã thay đổi. Vui lòng đăng nhập lại.");
        }
        sessions.requireCurrent(session);
        if (session.role() != RoleCode.ADMIN) throw new SecurityException("Chỉ quản trị viên được xem thống kê.");
    }

    private static void validate(StatisticsPeriod period, StatisticsGranularity granularity, int topLimit) {
        if (period == null || period.start() == null || period.end() == null || period.start().isBefore(MIN_DATE)
                || period.end().isAfter(MAX_END) || period.start().isAfter(period.end())
                || ChronoUnit.DAYS.between(period.start(), period.end()) >= MAX_DAYS) {
            throw new BusinessException("Khoảng thống kê phải hợp lệ và tối đa 366 ngày.");
        }
        if (granularity == null) throw new BusinessException("Vui lòng chọn tổng hợp theo ngày hoặc tháng.");
        if (topLimit < 1 || topLimit > MAX_TOP) throw new BusinessException("Giới hạn món phải từ 1 đến 100.");
    }
}
