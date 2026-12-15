package com.foodmanagement.model;

import java.time.LocalDateTime;

/** Validated database criteria with Vietnam-local, half-open date bounds. */
public record InvoiceHistoryQuery(String invoiceNumber, LocalDateTime fromInclusive,
                                  LocalDateTime toExclusive, PaymentMethod paymentMethod,
                                  int pageIndex, int pageSize) {
}
