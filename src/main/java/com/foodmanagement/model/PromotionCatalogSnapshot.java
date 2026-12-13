package com.foodmanagement.model;

import java.time.LocalDateTime;
import java.util.List;

/** Promotion catalog rows evaluated against one database reference time. */
public record PromotionCatalogSnapshot(List<Promotion> promotions, LocalDateTime referenceTime) {
    public PromotionCatalogSnapshot {
        promotions = List.copyOf(promotions);
    }
}
