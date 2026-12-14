package com.foodmanagement.model;

import java.util.List;
import java.util.Objects;

/** Immutable invoice totals and the original order-line snapshots used by later receipt views. */
public record InvoiceDetails(Invoice invoice, List<OrderDetail> lines) {
    public InvoiceDetails {
        Objects.requireNonNull(invoice, "invoice");
        lines = List.copyOf(Objects.requireNonNull(lines, "lines"));
        if (lines.stream().anyMatch(line -> line == null || line.orderId() != invoice.orderId())) {
            throw new IllegalArgumentException("Invoice lines must belong to the invoice order.");
        }
    }
}
