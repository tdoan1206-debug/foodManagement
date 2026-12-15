package com.foodmanagement.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Inclusive business dates in Asia/Ho_Chi_Minh. Validated by StatisticsService. */
public record StatisticsPeriod(LocalDate start, LocalDate end) {
    public LocalDateTime fromInclusive() { return start.atStartOfDay(); }
    public LocalDateTime toExclusive() { return end.plusDays(1).atStartOfDay(); }
}
