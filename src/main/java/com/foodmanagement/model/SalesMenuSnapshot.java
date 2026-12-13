package com.foodmanagement.model;

import java.time.LocalDateTime;
import java.util.List;

/** Available menu rows and current food-promotion links from one database read. */
public record SalesMenuSnapshot(List<Entry> entries, LocalDateTime referenceTime) {
    public SalesMenuSnapshot {
        entries = List.copyOf(entries);
    }

    public record Entry(Food food, Long linkedPromotionId, Promotion promotion) { }
}
