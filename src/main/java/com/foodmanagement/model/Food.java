package com.foodmanagement.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record Food(long id, long categoryId, Long promotionId, String name, String description,
                   BigDecimal price, String imagePath, boolean available, LocalDateTime createdAt) {
}
