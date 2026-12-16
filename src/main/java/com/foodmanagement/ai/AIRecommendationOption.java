package com.foodmanagement.ai;

import java.math.BigDecimal;
import java.util.List;

public record AIRecommendationOption(String title, String reason, List<AIRecommendedItem> items,
                                     BigDecimal subtotal, BigDecimal discountAmount, BigDecimal total) {
    public AIRecommendationOption {
        items = List.copyOf(items);
    }
}
