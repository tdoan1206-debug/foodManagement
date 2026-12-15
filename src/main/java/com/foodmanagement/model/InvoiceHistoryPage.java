package com.foodmanagement.model;

import java.util.List;

public record InvoiceHistoryPage(List<InvoiceHistoryEntry> entries, long totalCount, int pageIndex, int pageSize) {
    public InvoiceHistoryPage {
        entries = List.copyOf(entries);
    }
}
