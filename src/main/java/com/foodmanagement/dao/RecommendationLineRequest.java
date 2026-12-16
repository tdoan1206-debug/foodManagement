package com.foodmanagement.dao;

import java.math.BigDecimal;

/** Validated menu identity and preview price supplied by the POS confirmation flow. */
public record RecommendationLineRequest(long foodId, int quantity, BigDecimal expectedUnitPrice,
        Long expectedLinkedPromotionId, Long expectedEffectivePromotionId,
        String expectedPromotionName, BigDecimal expectedPromotionPercent) { }
