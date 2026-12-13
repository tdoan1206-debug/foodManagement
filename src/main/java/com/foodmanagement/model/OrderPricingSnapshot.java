package com.foodmanagement.model;

import java.time.LocalDateTime;
import java.util.List;

/** Order rows, current food-to-promotion links, and one database reference time. */
public record OrderPricingSnapshot(FoodOrder order, List<Line> lines, LocalDateTime referenceTime) {
    public OrderPricingSnapshot {
        lines = List.copyOf(lines);
    }

    public record Line(OrderDetail detail, Long linkedPromotionId, Promotion promotion) { }
}
