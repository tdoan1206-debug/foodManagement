package com.foodmanagement.model;

import java.time.LocalDate;
import java.util.List;

/** Staff data has no business revenue or best-seller fields. */
public sealed interface DashboardData permits DashboardData.Admin, DashboardData.Staff {
    LocalDate date();
    DashboardOperations operations();
    List<InvoiceHistoryEntry> recentInvoices();

    record Admin(LocalDate date, DashboardOperations operations, List<InvoiceHistoryEntry> recentInvoices,
                 RevenuePoint today, RevenueOverview month, List<RevenuePoint> week,
                 List<BestSellingFood> bestSellers) implements DashboardData {
        public Admin {
            recentInvoices = List.copyOf(recentInvoices);
            week = List.copyOf(week);
            bestSellers = List.copyOf(bestSellers);
        }
    }

    record Staff(LocalDate date, DashboardOperations operations,
                 List<InvoiceHistoryEntry> recentInvoices) implements DashboardData {
        public Staff { recentInvoices = List.copyOf(recentInvoices); }
    }
}
