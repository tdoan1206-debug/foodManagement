package com.foodmanagement.service;

import com.foodmanagement.model.Promotion;

import java.math.BigDecimal;

/** Shared validation for promotion values read from persistence. */
final class PromotionRules {
    private PromotionRules() { }

    static BigDecimal requireValidDiscount(Promotion promotion) {
        if (promotion == null || promotion.name() == null || promotion.name().isBlank()
                || promotion.startsAt() == null || promotion.endsAt() == null
                || !promotion.endsAt().isAfter(promotion.startsAt())) {
            throw new BusinessException("Dữ liệu khuyến mại không hợp lệ. Vui lòng nhờ quản trị viên kiểm tra.");
        }
        BigDecimal percent = promotion.discountPercent();
        if (percent == null || percent.scale() > 2 || percent.precision() > 5
                || percent.signum() <= 0 || percent.compareTo(new BigDecimal("100")) > 0) {
            throw new BusinessException("Mức giảm của khuyến mại không hợp lệ. Vui lòng nhờ quản trị viên kiểm tra.");
        }
        return percent;
    }
}
