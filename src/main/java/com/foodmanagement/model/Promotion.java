package com.foodmanagement.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record Promotion(long id, String name, BigDecimal discountPercent,
                        LocalDateTime startsAt, LocalDateTime endsAt, boolean active) {
    /** The start is inclusive and the end is exclusive, matching PromotionDao.findUsableNow(). */
    public boolean isUsableAt(LocalDateTime currentTime) {
        return currentTime != null && active && startsAt != null && endsAt != null
                && !currentTime.isBefore(startsAt) && currentTime.isBefore(endsAt);
    }
}
