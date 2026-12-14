package com.foodmanagement.dao;

import com.foodmanagement.model.InvoicePdfMetadata;

import java.sql.SQLException;
import java.util.Optional;

/** Read-only lookup of current table and cashier names associated with a stored invoice. */
public interface InvoicePdfMetadataRepository {
    Optional<InvoicePdfMetadata> findByInvoice(long invoiceId, long orderId, long settledBy)
            throws SQLException;
}
