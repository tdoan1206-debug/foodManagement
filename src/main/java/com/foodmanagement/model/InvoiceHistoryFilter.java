package com.foodmanagement.model;

import java.time.LocalDate;

/** User-entered filters. Page indexes start at zero. A null method means all methods. */
public record InvoiceHistoryFilter(String invoiceNumber, LocalDate startDate, LocalDate endDate,
                                   String paymentMethod, int pageIndex, int pageSize) {
    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 100;

    public static InvoiceHistoryFilter defaults() {
        return new InvoiceHistoryFilter(null, null, null, null, 0, DEFAULT_PAGE_SIZE);
    }
}
