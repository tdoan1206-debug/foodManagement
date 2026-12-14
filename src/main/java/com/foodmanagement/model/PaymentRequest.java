package com.foodmanagement.model;

import java.math.BigDecimal;

/** Payment choices plus the quote the user last confirmed. Quote amounts are comparison-only. */
public record PaymentRequest(long orderId, PaymentMethod paymentMethod, BigDecimal amountReceived,
                             OrderSummary confirmedSummary) {
}
