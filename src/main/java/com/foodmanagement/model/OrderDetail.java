package com.foodmanagement.model;

import java.math.BigDecimal;

public record OrderDetail(long id, long orderId, long foodId, String foodNameSnapshot,
                          int quantity, BigDecimal unitPrice, String note) {
    public BigDecimal lineTotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}
