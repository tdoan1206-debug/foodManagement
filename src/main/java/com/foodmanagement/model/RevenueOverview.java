package com.foodmanagement.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record RevenueOverview(BigDecimal subtotal, BigDecimal discount, BigDecimal revenue,
                              long invoiceCount, BigDecimal averageInvoice, long quantitySold) {
    public static RevenueOverview of(BigDecimal subtotal, BigDecimal discount, BigDecimal revenue,
                                     long invoiceCount, long quantitySold) {
        BigDecimal average = invoiceCount == 0 ? new BigDecimal("0.00")
                : revenue.divide(BigDecimal.valueOf(invoiceCount), 2, RoundingMode.HALF_UP);
        return new RevenueOverview(subtotal, discount, revenue, invoiceCount, average, quantitySold);
    }
}
