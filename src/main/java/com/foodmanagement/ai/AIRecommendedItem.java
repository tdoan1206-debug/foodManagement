package com.foodmanagement.ai;

import java.math.BigDecimal;

/** Menu identity and all amounts are loaded or calculated by Java, never trusted from model output. */
public record AIRecommendedItem(long foodId, String name, String category, int quantity,
                                BigDecimal unitPrice, BigDecimal unitDiscount,
                                BigDecimal unitEstimatedPrice, BigDecimal grossAmount,
                                BigDecimal discountAmount, BigDecimal estimatedTotal,
                                String promotionName, BigDecimal promotionPercent) { }
