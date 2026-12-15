package com.foodmanagement.model;

import java.math.BigDecimal;

public record PaymentStatistics(PaymentMethod method, long invoiceCount, BigDecimal revenue) {
    public static PaymentStatistics zero(PaymentMethod method) {
        return new PaymentStatistics(method, 0, new BigDecimal("0.00"));
    }
}
