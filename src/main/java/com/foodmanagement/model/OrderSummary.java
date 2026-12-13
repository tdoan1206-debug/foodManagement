package com.foodmanagement.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/** Order details with backend-calculated subtotal, discount, and payable estimate. */
public record OrderSummary(FoodOrder order, List<OrderLinePricing> lines, BigDecimal subtotal,
                           BigDecimal discountAmount, BigDecimal totalAmount) {
    public static final BigDecimal MAX_INVOICE_SUBTOTAL = new BigDecimal("999999999999.99");

    public OrderSummary {
        Objects.requireNonNull(order, "order");
        lines = List.copyOf(lines);
        Objects.requireNonNull(subtotal, "subtotal");
        Objects.requireNonNull(discountAmount, "discountAmount");
        Objects.requireNonNull(totalAmount, "totalAmount");

        BigDecimal calculatedSubtotal = BigDecimal.ZERO.setScale(2);
        BigDecimal calculatedDiscount = BigDecimal.ZERO.setScale(2);
        BigDecimal calculatedTotal = BigDecimal.ZERO.setScale(2);
        for (OrderLinePricing line : lines) {
            Objects.requireNonNull(line, "line");
            calculatedSubtotal = calculatedSubtotal.add(line.grossAmount());
            calculatedDiscount = calculatedDiscount.add(line.discountAmount());
            calculatedTotal = calculatedTotal.add(line.totalAmount());
        }
        if (subtotal.compareTo(calculatedSubtotal) != 0
                || discountAmount.compareTo(calculatedDiscount) != 0
                || totalAmount.compareTo(calculatedTotal) != 0
                || calculatedSubtotal.compareTo(MAX_INVOICE_SUBTOTAL) > 0
                || calculatedDiscount.compareTo(calculatedSubtotal) > 0
                || calculatedTotal.compareTo(calculatedSubtotal.subtract(calculatedDiscount)) != 0) {
            throw new IllegalArgumentException("Order summary amounts must match the calculated detail lines.");
        }
        subtotal = calculatedSubtotal;
        discountAmount = calculatedDiscount;
        totalAmount = calculatedTotal;
    }

    /** Persisted rows without their read-only pricing details. */
    public List<OrderDetail> details() {
        return lines.stream().map(OrderLinePricing::detail).toList();
    }
}
