package com.foodmanagement.model;

import java.math.BigDecimal;
import java.util.Objects;

/** A read-only price calculation for one persisted order detail. */
public record OrderLinePricing(OrderDetail detail, Promotion promotion,
                               BigDecimal grossAmount, BigDecimal discountAmount, BigDecimal totalAmount) {
    public OrderLinePricing {
        Objects.requireNonNull(detail, "detail");
        Objects.requireNonNull(grossAmount, "grossAmount");
        Objects.requireNonNull(discountAmount, "discountAmount");
        Objects.requireNonNull(totalAmount, "totalAmount");
        if (grossAmount.scale() > 2 || discountAmount.scale() > 2 || totalAmount.scale() > 2
                || grossAmount.signum() < 0 || discountAmount.signum() < 0 || totalAmount.signum() < 0
                || discountAmount.compareTo(grossAmount) > 0
                || totalAmount.compareTo(grossAmount.subtract(discountAmount)) != 0) {
            throw new IllegalArgumentException("Order line amounts are inconsistent.");
        }
    }
}
