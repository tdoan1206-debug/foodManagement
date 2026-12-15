package com.foodmanagement.model;

import java.util.Objects;

/** Invoice amounts are historical. Table and cashier names are current labels. */
public record InvoiceHistoryEntry(Invoice invoice, String tableName, String settledByName) {
    public InvoiceHistoryEntry {
        Objects.requireNonNull(invoice);
        Objects.requireNonNull(tableName);
        Objects.requireNonNull(settledByName);
    }
}
