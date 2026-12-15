package com.foodmanagement.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Date is the first day of the month for monthly points. */
public record RevenuePoint(LocalDate date, BigDecimal revenue, long invoiceCount) {
    public static RevenuePoint zero(LocalDate date) {
        return new RevenuePoint(date, new BigDecimal("0.00"), 0);
    }
}
