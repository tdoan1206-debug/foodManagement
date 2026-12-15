package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.model.Invoice;
import com.foodmanagement.model.InvoiceDetails;
import com.foodmanagement.model.Invoice;
import com.foodmanagement.model.InvoiceHistoryDetails;
import com.foodmanagement.model.InvoiceHistoryEntry;
import com.foodmanagement.model.InvoiceHistoryPage;
import com.foodmanagement.model.InvoiceHistoryQuery;
import com.foodmanagement.model.FoodOrder;
import com.foodmanagement.model.OrderDetail;
import com.foodmanagement.model.OrderPricingSnapshot;
import com.foodmanagement.model.OrderStatus;
import com.foodmanagement.model.OrderSummary;
import com.foodmanagement.model.PaymentMethod;
import com.foodmanagement.model.PaymentRequest;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.service.OrderPricingService;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** JDBC invoice persistence and atomic order settlement. */
public final class InvoiceDao implements InvoiceRepository {
    private static final String INVOICE_COLUMNS = "i.id AS invoice_id, i.invoice_number, i.order_id, i.settled_by, "
            + "i.subtotal, i.discount_amount, i.total_amount, i.amount_received, i.change_amount, "
            + "i.payment_method, i.paid_at";
    private static final String HISTORY_FROM = " FROM invoices i JOIN orders o ON o.id = i.order_id "
            + "LEFT JOIN restaurant_tables t ON t.id = o.table_id LEFT JOIN users u ON u.id = i.settled_by ";
    private final InvoiceConnectionProvider connections;
    private final OrderPricingService pricing;

    public InvoiceDao() {
        this(DatabaseConnection::open, new OrderPricingService());
    }

    InvoiceDao(InvoiceConnectionProvider connections) {
        this(connections, new OrderPricingService());
    }

    InvoiceDao(InvoiceConnectionProvider connections, OrderPricingService pricing) {
        this.connections = Objects.requireNonNull(connections);
        this.pricing = Objects.requireNonNull(pricing);
    }

    @Override
    public OrderPricingSnapshot findPricingSnapshotByOrderId(long orderId) throws SQLException {
        try (Connection connection = connections.open()) {
            return OrderDao.readPricingSnapshot(connection, orderId);
        }
    }

    @Override
    public InvoiceDetails settle(PaymentRequest request, long settledBy, RoleCode sessionRole) throws SQLException {
        if (request == null || request.orderId() <= 0) {
            throw new InvoicePaymentException(InvoicePaymentException.Reason.INVALID_PAYMENT);
        }
        try (Connection connection = connections.open()) {
            connection.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            connection.setAutoCommit(false);
            try {
                verifyActor(connection, settledBy, sessionRole);

                Long expectedTableId = readOrderTableId(connection, request.orderId());
                if (expectedTableId == null) {
                    throw new InvoicePaymentException(InvoicePaymentException.Reason.ORDER_NOT_FOUND);
                }
                Boolean tableActive = lockTable(connection, expectedTableId);
                if (tableActive == null) {
                    throw new InvoicePaymentException(InvoicePaymentException.Reason.TABLE_NOT_FOUND);
                }
                if (!tableActive) {
                    throw new InvoicePaymentException(InvoicePaymentException.Reason.TABLE_INACTIVE);
                }

                LockedOrder order = lockOrder(connection, request.orderId());
                if (order == null) {
                    throw new InvoicePaymentException(InvoicePaymentException.Reason.ORDER_NOT_FOUND);
                }
                if (order.tableId() != expectedTableId) {
                    throw new InvoicePaymentException(InvoicePaymentException.Reason.ORDER_TABLE_MISMATCH);
                }
                if (order.status() != OrderStatus.OPEN) {
                    throw new InvoicePaymentException(InvoicePaymentException.Reason.ORDER_NOT_OPEN);
                }
                if (hasOtherOpenOrder(connection, expectedTableId, request.orderId())) {
                    throw new InvoicePaymentException(InvoicePaymentException.Reason.OPEN_ORDER_MISMATCH);
                }
                if (invoiceExists(connection, request.orderId())) {
                    throw new InvoicePaymentException(InvoicePaymentException.Reason.INVOICE_EXISTS);
                }

                int lockedLineCount = lockOrderDetails(connection, request.orderId());
                if (lockedLineCount == 0) {
                    throw new InvoicePaymentException(InvoicePaymentException.Reason.EMPTY_ORDER);
                }
                OrderPricingSnapshot snapshot = OrderDao.readPricingSnapshot(connection, request.orderId());
                if (snapshot == null || snapshot.order().tableId() != expectedTableId
                        || snapshot.order().status() != OrderStatus.OPEN) {
                    throw new InvoicePaymentException(InvoicePaymentException.Reason.ORDER_TABLE_MISMATCH);
                }
                OrderSummary currentSummary = pricing.calculate(snapshot);
                if (request.confirmedSummary() == null || !request.confirmedSummary().equals(currentSummary)) {
                    throw new InvoicePaymentException(InvoicePaymentException.Reason.QUOTE_CHANGED);
                }

                PaymentAmounts amounts = paymentAmounts(request, currentSummary.totalAmount());
                LocalDateTime paidAt = snapshot.referenceTime();
                long invoiceId = insertInvoice(connection, request.orderId(), settledBy, request.paymentMethod(),
                        currentSummary, amounts, paidAt);
                if (markOrderPaid(connection, request.orderId(), paidAt) != 1) {
                    throw new InvoicePaymentException(InvoicePaymentException.Reason.ORDER_UPDATE_CONFLICT);
                }
                InvoiceDetails details = findDetails(connection, "i.id = ?", invoiceId)
                        .orElseThrow(() -> new SQLException("Invoice could not be read after insertion."));
                connection.commit();
                return details;
            } catch (SQLException exception) {
                rollback(connection, exception);
                RuntimeException paymentFailure = translate(exception);
                if (paymentFailure != null) throw paymentFailure;
                throw exception;
            } catch (RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    @Override
    public Optional<InvoiceDetails> findById(long invoiceId) throws SQLException {
        if (invoiceId <= 0) return Optional.empty();
        try (Connection connection = connections.open()) {
            return findDetails(connection, "i.id = ?", invoiceId);
        }
    }

    @Override
    public Optional<InvoiceDetails> findByOrderId(long orderId) throws SQLException {
        if (orderId <= 0) return Optional.empty();
        try (Connection connection = connections.open()) {
            return findDetails(connection, "i.order_id = ?", orderId);
        }
    }

    @Override
    public InvoiceHistoryPage searchPaidHistory(InvoiceHistoryQuery query) throws SQLException {
        Objects.requireNonNull(query);
        if (query.pageIndex() < 0 || query.pageSize() < 1 || query.pageSize() > 100) {
            throw new IllegalArgumentException("Invalid history pagination.");
        }
        StringBuilder where = new StringBuilder(" WHERE o.status = 'PAID'");
        List<Object> parameters = new ArrayList<>();
        if (query.invoiceNumber() != null) {
            where.append(" AND i.invoice_number LIKE ? ESCAPE '!'");
            String literal = query.invoiceNumber().replace("!", "!!").replace("%", "!%").replace("_", "!_");
            parameters.add("%" + literal + "%");
        }
        if (query.fromInclusive() != null) {
            where.append(" AND i.paid_at >= ?");
            parameters.add(query.fromInclusive());
        }
        if (query.toExclusive() != null) {
            where.append(" AND i.paid_at < ?");
            parameters.add(query.toExclusive());
        }
        if (query.paymentMethod() != null) {
            where.append(" AND i.payment_method = ?");
            parameters.add(query.paymentMethod().name());
        }
        try (Connection connection = connections.open()) {
            connection.setReadOnly(true);
            connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            connection.setAutoCommit(false);
            long total;
            try (PreparedStatement count = connection.prepareStatement("SELECT COUNT(*)" + HISTORY_FROM + where)) {
                bindHistory(count, parameters);
                try (ResultSet rows = count.executeQuery()) {
                    rows.next();
                    total = rows.getLong(1);
                }
            }
            List<InvoiceHistoryEntry> entries = new ArrayList<>();
            String sql = "SELECT " + INVOICE_COLUMNS + ", t.table_name, u.full_name" + HISTORY_FROM + where
                    + " ORDER BY i.paid_at DESC, i.id DESC LIMIT ? OFFSET ?";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                bindHistory(statement, parameters);
                statement.setInt(parameters.size() + 1, query.pageSize());
                statement.setLong(parameters.size() + 2, (long) query.pageIndex() * query.pageSize());
                try (ResultSet rows = statement.executeQuery()) {
                    while (rows.next()) {
                        entries.add(new InvoiceHistoryEntry(readInvoice(rows), requiredLabel(rows, "table_name"),
                                requiredLabel(rows, "full_name")));
                    }
                }
            }
            connection.commit();
            return new InvoiceHistoryPage(entries, total, query.pageIndex(), query.pageSize());
        }
    }

    @Override
    public Optional<InvoiceHistoryDetails> findPaidHistoryById(long invoiceId) throws SQLException {
        if (invoiceId <= 0) return Optional.empty();
        String sql = "SELECT o.id AS linked_order_id, o.table_id, o.created_by, o.status, o.opened_at, o.closed_at, "
                + "t.table_name, u.full_name FROM invoices i LEFT JOIN orders o ON o.id = i.order_id "
                + "LEFT JOIN restaurant_tables t ON t.id = o.table_id LEFT JOIN users u ON u.id = i.settled_by "
                + "WHERE i.id = ?";
        try (Connection connection = connections.open()) {
            connection.setReadOnly(true);
            connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            connection.setAutoCommit(false);
            FoodOrder order;
            String tableName;
            String cashierName;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setLong(1, invoiceId);
                try (ResultSet row = statement.executeQuery()) {
                    if (!row.next()) return Optional.empty();
                    String status = row.getString("status");
                    if (status == null) throw new SQLIntegrityConstraintViolationException("Hóa đơn thiếu đơn hàng liên kết.");
                    if (!OrderStatus.PAID.name().equals(status)) return Optional.empty();
                    order = new FoodOrder(row.getLong("linked_order_id"), row.getLong("table_id"),
                            row.getLong("created_by"), OrderStatus.PAID,
                            row.getObject("opened_at", LocalDateTime.class), row.getObject("closed_at", LocalDateTime.class));
                    tableName = requiredLabel(row, "table_name");
                    cashierName = requiredLabel(row, "full_name");
                }
            }
            InvoiceDetails details = findDetails(connection, "i.id = ?", invoiceId)
                    .orElseThrow(() -> new SQLIntegrityConstraintViolationException("Không đọc được hóa đơn liên kết."));
            if (details.lines().isEmpty()) {
                throw new SQLIntegrityConstraintViolationException("Hóa đơn không có chi tiết món.");
            }
            connection.commit();
            return Optional.of(new InvoiceHistoryDetails(details, order, tableName, cashierName));
        }
    }

    private static void bindHistory(PreparedStatement statement, List<Object> parameters) throws SQLException {
        for (int index = 0; index < parameters.size(); index++) {
            Object value = parameters.get(index);
            if (value instanceof LocalDateTime dateTime) statement.setObject(index + 1, dateTime);
            else statement.setString(index + 1, (String) value);
        }
    }

    private static String requiredLabel(ResultSet row, String column) throws SQLException {
        String label = row.getString(column);
        if (label == null || label.isBlank()) {
            throw new SQLIntegrityConstraintViolationException("Hóa đơn thiếu thông tin bàn hoặc nhân viên liên kết.");
        }
        return label;
    }

    private static void verifyActor(Connection connection, long actorId, RoleCode sessionRole) throws SQLException {
        if (actorId <= 0 || sessionRole == null
                || (sessionRole != RoleCode.ADMIN && sessionRole != RoleCode.STAFF)) {
            throw new InvoicePaymentException(InvoicePaymentException.Reason.ACTOR_ROLE_CHANGED);
        }
        String sql = "SELECT u.is_active, r.code FROM users u JOIN roles r ON r.id = u.role_id "
                + "WHERE u.id = ? FOR SHARE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, actorId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new InvoicePaymentException(InvoicePaymentException.Reason.ACTOR_NOT_FOUND);
                }
                if (!resultSet.getBoolean("is_active")) {
                    throw new InvoicePaymentException(InvoicePaymentException.Reason.ACTOR_INACTIVE);
                }
                String currentRole = resultSet.getString("code");
                if (!sessionRole.name().equals(currentRole)) {
                    throw new InvoicePaymentException(InvoicePaymentException.Reason.ACTOR_ROLE_CHANGED);
                }
            }
        }
    }

    private static Long readOrderTableId(Connection connection, long orderId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT table_id FROM orders WHERE id = ?")) {
            statement.setLong(1, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getLong(1) : null;
            }
        }
    }

    private static Boolean lockTable(Connection connection, long tableId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT is_active FROM restaurant_tables WHERE id = ? FOR UPDATE")) {
            statement.setLong(1, tableId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getBoolean(1) : null;
            }
        }
    }

    private static LockedOrder lockOrder(Connection connection, long orderId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT table_id, status FROM orders WHERE id = ? FOR UPDATE")) {
            statement.setLong(1, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? new LockedOrder(resultSet.getLong("table_id"),
                        OrderStatus.valueOf(resultSet.getString("status"))) : null;
            }
        }
    }

    private static boolean hasOtherOpenOrder(Connection connection, long tableId, long orderId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM orders WHERE table_id = ? AND status = 'OPEN' AND id <> ? LIMIT 1")) {
            statement.setLong(1, tableId);
            statement.setLong(2, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private static boolean invoiceExists(Connection connection, long orderId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM invoices WHERE order_id = ? LIMIT 1")) {
            statement.setLong(1, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private static int lockOrderDetails(Connection connection, long orderId) throws SQLException {
        int count = 0;
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id FROM order_details WHERE order_id = ? ORDER BY id FOR UPDATE")) {
            statement.setLong(1, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) count++;
            }
        }
        return count;
    }

    static PaymentAmounts paymentAmounts(PaymentRequest request, BigDecimal total) {
        PaymentMethod method = request.paymentMethod();
        if (method == null || total == null || total.signum() < 0
                || total.compareTo(OrderSummary.MAX_INVOICE_SUBTOTAL) > 0) {
            throw new InvoicePaymentException(InvoicePaymentException.Reason.INVALID_PAYMENT);
        }
        BigDecimal zero = BigDecimal.ZERO.setScale(2);
        if (method == PaymentMethod.TRANSFER_SIMULATED) {
            if (request.amountReceived() != null) {
                throw new InvoicePaymentException(InvoicePaymentException.Reason.INVALID_PAYMENT);
            }
            return new PaymentAmounts(total.setScale(2), zero);
        }

        BigDecimal received = request.amountReceived();
        if (received == null || received.scale() > 2 || received.signum() < 0
                || received.compareTo(OrderSummary.MAX_INVOICE_SUBTOTAL) > 0) {
            throw new InvoicePaymentException(InvoicePaymentException.Reason.INVALID_PAYMENT);
        }
        BigDecimal canonicalReceived = received.setScale(2);
        if (canonicalReceived.compareTo(total) < 0) {
            throw new InvoicePaymentException(InvoicePaymentException.Reason.INVALID_PAYMENT);
        }
        return new PaymentAmounts(canonicalReceived, canonicalReceived.subtract(total).setScale(2));
    }

    private static long insertInvoice(Connection connection, long orderId, long settledBy, PaymentMethod method,
                                      OrderSummary summary, PaymentAmounts amounts, LocalDateTime paidAt)
            throws SQLException {
        String sql = "INSERT INTO invoices(invoice_number, order_id, settled_by, subtotal, discount_amount, "
                + "total_amount, amount_received, change_amount, payment_method, paid_at) "
                + "VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, "INV-" + orderId);
            statement.setLong(2, orderId);
            statement.setLong(3, settledBy);
            statement.setBigDecimal(4, summary.subtotal());
            statement.setBigDecimal(5, summary.discountAmount());
            statement.setBigDecimal(6, summary.totalAmount());
            statement.setBigDecimal(7, amounts.received());
            statement.setBigDecimal(8, amounts.change());
            statement.setString(9, method.name());
            statement.setTimestamp(10, Timestamp.valueOf(paidAt));
            if (statement.executeUpdate() != 1) throw new SQLException("Invoice insert did not affect one row.");
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("MySQL did not return the new invoice ID.");
                return keys.getLong(1);
            }
        }
    }

    private static int markOrderPaid(Connection connection, long orderId, LocalDateTime paidAt) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE orders SET status = 'PAID', closed_at = ? WHERE id = ? AND status = 'OPEN'")) {
            statement.setTimestamp(1, Timestamp.valueOf(paidAt));
            statement.setLong(2, orderId);
            return statement.executeUpdate();
        }
    }

    private static Optional<InvoiceDetails> findDetails(Connection connection, String predicate, long value)
            throws SQLException {
        String sql = "SELECT " + INVOICE_COLUMNS
                + ", d.id AS detail_id, d.food_id, d.food_name_snapshot, d.quantity, d.unit_price, d.note "
                + "FROM invoices i LEFT JOIN order_details d ON d.order_id = i.order_id WHERE " + predicate
                + " ORDER BY d.id";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, value);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) return Optional.empty();
                Invoice invoice = readInvoice(resultSet);
                List<OrderDetail> lines = new ArrayList<>();
                do {
                    long detailId = resultSet.getLong("detail_id");
                    if (!resultSet.wasNull()) {
                        lines.add(new OrderDetail(detailId, invoice.orderId(), resultSet.getLong("food_id"),
                                resultSet.getString("food_name_snapshot"), resultSet.getInt("quantity"),
                                resultSet.getBigDecimal("unit_price"), resultSet.getString("note")));
                    }
                } while (resultSet.next());
                return Optional.of(new InvoiceDetails(invoice, lines));
            }
        }
    }

    private static Invoice readInvoice(ResultSet row) throws SQLException {
        return new Invoice(row.getLong("invoice_id"), row.getString("invoice_number"),
                row.getLong("order_id"), row.getLong("settled_by"), row.getBigDecimal("subtotal"),
                row.getBigDecimal("discount_amount"), row.getBigDecimal("total_amount"),
                row.getBigDecimal("amount_received"), row.getBigDecimal("change_amount"),
                PaymentMethod.valueOf(row.getString("payment_method")), row.getObject("paid_at", LocalDateTime.class));
    }

    private static LocalDateTime localDateTime(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }

    private static RuntimeException translate(SQLException exception) {
        for (SQLException current = exception; current != null; current = current.getNextException()) {
            if (current.getErrorCode() == 1062) {
                return new InvoicePaymentException(InvoicePaymentException.Reason.INVOICE_EXISTS);
            }
            if (current.getErrorCode() == 1205 || current.getErrorCode() == 1213
                    || "40001".equals(current.getSQLState())) {
                return new InvoicePaymentException(InvoicePaymentException.Reason.CONCURRENT_UPDATE);
            }
        }
        return null;
    }

    private static void rollback(Connection connection, Exception failure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
        }
    }

    private record LockedOrder(long tableId, OrderStatus status) { }

    record PaymentAmounts(BigDecimal received, BigDecimal change) { }
}
