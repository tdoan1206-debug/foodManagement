package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.model.*;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** MySQL 8 aggregates. All sections share a read-only repeatable-read snapshot. */
public final class StatisticsDao implements StatisticsRepository {
    private static final String ELIGIBLE = """
            WITH candidates AS (
                SELECT i.id, i.order_id, i.paid_at, i.subtotal, i.discount_amount,
                       i.total_amount, i.payment_method
                FROM invoices i JOIN orders o ON o.id = i.order_id
                WHERE i.paid_at >= ? AND i.paid_at < ? AND o.status = 'PAID'
                  AND TRIM(i.invoice_number) <> ''
                  AND i.payment_method IN ('CASH', 'TRANSFER_SIMULATED')
                  AND i.subtotal >= 0 AND i.discount_amount BETWEEN 0 AND i.subtotal
                  AND i.total_amount = i.subtotal - i.discount_amount
                  AND i.amount_received >= i.total_amount
                  AND i.change_amount = i.amount_received - i.total_amount
                  AND (i.payment_method <> 'TRANSFER_SIMULATED'
                       OR (i.amount_received = i.total_amount AND i.change_amount = 0))
            ), line_totals AS (
                SELECT d.order_id, SUM(d.quantity) AS units, SUM(d.unit_price * d.quantity) AS gross
                FROM order_details d JOIN candidates c ON c.order_id = d.order_id
                GROUP BY d.order_id
            ), eligible AS (
                SELECT c.*, l.units FROM candidates c JOIN line_totals l ON l.order_id = c.order_id
                WHERE c.subtotal = l.gross
            )
            """;

    private final ConnectionSource connections;

    public StatisticsDao() { this(DatabaseConnection::open); }

    StatisticsDao(ConnectionSource connections) { this.connections = Objects.requireNonNull(connections); }

    @Override
    public StatisticsReport load(StatisticsPeriod period, StatisticsGranularity granularity, int topLimit)
            throws SQLException {
        Objects.requireNonNull(period);
        Objects.requireNonNull(granularity);
        if (topLimit < 1 || topLimit > 100) throw new IllegalArgumentException("Invalid top limit.");
        try (Connection connection = connections.open()) {
            connection.setReadOnly(true);
            connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            connection.setAutoCommit(false);
            try {
                RevenueOverview overview = overview(connection, period);
                List<RevenuePoint> series = series(connection, period, granularity);
                List<PaymentStatistics> payments = payments(connection, period);
                List<BestSellingFood> top = bestSellers(connection, period, topLimit);
                connection.commit();
                return new StatisticsReport(period, granularity, overview, series, payments, top);
            } catch (SQLException | RuntimeException failure) {
                try { connection.rollback(); } catch (SQLException rollback) { failure.addSuppressed(rollback); }
                throw failure;
            }
        }
    }

    private static RevenueOverview overview(Connection connection, StatisticsPeriod period) throws SQLException {
        String sql = ELIGIBLE + """
                SELECT COALESCE(SUM(subtotal), 0), COALESCE(SUM(discount_amount), 0),
                       COALESCE(SUM(total_amount), 0), COUNT(*), COALESCE(SUM(units), 0)
                FROM eligible
                """;
        try (PreparedStatement statement = prepare(connection, sql, period);
             ResultSet rows = statement.executeQuery()) {
            rows.next();
            return RevenueOverview.of(money(rows, 1), money(rows, 2), money(rows, 3),
                    rows.getLong(4), rows.getLong(5));
        }
    }

    private static List<RevenuePoint> series(Connection connection, StatisticsPeriod period,
                                             StatisticsGranularity granularity) throws SQLException {
        String bucket = granularity == StatisticsGranularity.DAY ? "DATE(paid_at)"
                : "CAST(DATE_FORMAT(paid_at, '%Y-%m-01') AS DATE)";
        String sql = ELIGIBLE + "SELECT " + bucket + " AS bucket, SUM(total_amount), COUNT(*) "
                + "FROM eligible GROUP BY bucket ORDER BY bucket";
        List<RevenuePoint> result = new ArrayList<>();
        try (PreparedStatement statement = prepare(connection, sql, period);
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) result.add(new RevenuePoint(rows.getObject(1, LocalDate.class),
                    money(rows, 2), rows.getLong(3)));
        }
        return result;
    }

    private static List<PaymentStatistics> payments(Connection connection, StatisticsPeriod period)
            throws SQLException {
        String sql = ELIGIBLE + """
                SELECT payment_method, COUNT(*), SUM(total_amount)
                FROM eligible GROUP BY payment_method
                """;
        List<PaymentStatistics> result = new ArrayList<>();
        try (PreparedStatement statement = prepare(connection, sql, period);
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) result.add(new PaymentStatistics(PaymentMethod.valueOf(rows.getString(1)),
                    rows.getLong(2), money(rows, 3)));
        }
        return result;
    }

    private static List<BestSellingFood> bestSellers(Connection connection, StatisticsPeriod period, int limit)
            throws SQLException {
        String sql = ELIGIBLE + """
                , food_sales AS (
                    SELECT d.food_id, SUM(d.quantity) AS units, SUM(d.unit_price * d.quantity) AS gross
                    FROM eligible e JOIN order_details d ON d.order_id = e.order_id
                    GROUP BY d.food_id
                ), food_names AS (
                    SELECT d.food_id, d.food_name_snapshot,
                           ROW_NUMBER() OVER (PARTITION BY d.food_id
                               ORDER BY e.paid_at DESC, e.id DESC, d.id DESC) AS name_rank
                    FROM eligible e JOIN order_details d ON d.order_id = e.order_id
                )
                SELECT s.food_id, n.food_name_snapshot, s.units, s.gross
                FROM food_sales s JOIN food_names n ON n.food_id = s.food_id AND n.name_rank = 1
                ORDER BY s.units DESC, s.gross DESC, s.food_id ASC
                LIMIT ?
                """;
        try (PreparedStatement statement = prepare(connection, sql, period)) {
            statement.setInt(3, limit);
            List<BestSellingFood> result = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) result.add(new BestSellingFood(rows.getLong(1), rows.getString(2),
                        rows.getLong(3), money(rows, 4)));
            }
            return result;
        }
    }

    private static PreparedStatement prepare(Connection connection, String sql, StatisticsPeriod period)
            throws SQLException {
        PreparedStatement statement = connection.prepareStatement(sql);
        try {
            // MySQL DATETIME stores Vietnam-local wall time. No instant conversion is applied.
            statement.setObject(1, period.fromInclusive());
            statement.setObject(2, period.toExclusive());
            return statement;
        } catch (SQLException failure) {
            try { statement.close(); } catch (SQLException close) { failure.addSuppressed(close); }
            throw failure;
        }
    }

    private static BigDecimal money(ResultSet rows, int column) throws SQLException {
        return rows.getBigDecimal(column).setScale(2);
    }

    @FunctionalInterface
    interface ConnectionSource { Connection open() throws SQLException; }
}
