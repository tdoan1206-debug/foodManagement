package com.foodmanagement.dao;

import com.foodmanagement.model.InvoiceDetails;
import com.foodmanagement.model.InvoiceHistoryDetails;
import com.foodmanagement.model.InvoiceHistoryPage;
import com.foodmanagement.model.InvoiceHistoryQuery;
import com.foodmanagement.model.OrderPricingSnapshot;
import com.foodmanagement.model.PaymentRequest;
import com.foodmanagement.security.RoleCode;

import java.sql.SQLException;
import java.util.Optional;

/** Invoice persistence, including atomic settlement and read-only invoice details. */
public interface InvoiceRepository {
    OrderPricingSnapshot findPricingSnapshotByOrderId(long orderId) throws SQLException;

    InvoiceDetails settle(PaymentRequest request, long settledBy, RoleCode sessionRole)
            throws SQLException;

    Optional<InvoiceDetails> findById(long invoiceId) throws SQLException;

    Optional<InvoiceDetails> findByOrderId(long orderId) throws SQLException;

    InvoiceHistoryPage searchPaidHistory(InvoiceHistoryQuery query) throws SQLException;

    Optional<InvoiceHistoryDetails> findPaidHistoryById(long invoiceId) throws SQLException;
}
