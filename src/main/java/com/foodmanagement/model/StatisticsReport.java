package com.foodmanagement.model;

import java.util.List;

/** One consistent read of all statistics for the inclusive period. */
public record StatisticsReport(StatisticsPeriod period, StatisticsGranularity granularity,
                               RevenueOverview overview, List<RevenuePoint> revenueSeries,
                               List<PaymentStatistics> payments, List<BestSellingFood> bestSellers) {
    public StatisticsReport {
        revenueSeries = List.copyOf(revenueSeries);
        payments = List.copyOf(payments);
        bestSellers = List.copyOf(bestSellers);
    }
}
