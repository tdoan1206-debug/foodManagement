package com.foodmanagement.model;

import java.util.Objects;

/** Historical invoice and order lines with current table and cashier labels. */
public record InvoiceHistoryDetails(InvoiceDetails details, FoodOrder order, String tableName, String settledByName) {
    public InvoiceHistoryDetails {
        Objects.requireNonNull(details);
        Objects.requireNonNull(order);
        Objects.requireNonNull(tableName);
        Objects.requireNonNull(settledByName);
        if (details.invoice().orderId() != order.id() || order.status() != OrderStatus.PAID) {
            throw new IllegalArgumentException("Invoice history requires its paid order.");
        }
    }
}
