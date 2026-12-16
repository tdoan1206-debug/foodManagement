package com.foodmanagement.service;

import java.math.BigDecimal;
import java.util.List;

/** Database-derived prices shown before the user confirms a recommendation. */
public record RecommendationOrderPreview(String title, List<Line> lines, BigDecimal total) {
    public RecommendationOrderPreview { lines = List.copyOf(lines); }
    public record Line(long foodId, String name, int quantity, BigDecimal unitPrice,
                       String promotionName, BigDecimal discount, BigDecimal lineTotal,
                       boolean updatedSinceRecommendation, Long linkedPromotionId,
                       Long effectivePromotionId, BigDecimal promotionPercent) { }
}
