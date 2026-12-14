package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.model.InvoicePdfMetadata;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;

/** Looks up current labels only; invoice totals and line snapshots come from InvoiceDetails. */
public final class InvoicePdfMetadataDao implements InvoicePdfMetadataRepository {
    private final InvoiceConnectionProvider connections;

    public InvoicePdfMetadataDao() {
        this(DatabaseConnection::open);
    }

    InvoicePdfMetadataDao(InvoiceConnectionProvider connections) {
        this.connections = Objects.requireNonNull(connections);
    }

    @Override
    public Optional<InvoicePdfMetadata> findByInvoice(long invoiceId, long orderId, long settledBy)
            throws SQLException {
        if (invoiceId <= 0 || orderId <= 0 || settledBy <= 0) return Optional.empty();
        String sql = "SELECT t.table_name, u.full_name "
                + "FROM invoices i JOIN orders o ON o.id = i.order_id "
                + "JOIN restaurant_tables t ON t.id = o.table_id "
                + "JOIN users u ON u.id = i.settled_by "
                + "WHERE i.id = ? AND i.order_id = ? AND i.settled_by = ?";
        try (Connection connection = connections.open()) {
            connection.setReadOnly(true);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setLong(1, invoiceId);
                statement.setLong(2, orderId);
                statement.setLong(3, settledBy);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) return Optional.empty();
                    return Optional.of(new InvoicePdfMetadata(result.getString("table_name"),
                            result.getString("full_name")));
                }
            }
        }
    }
}
