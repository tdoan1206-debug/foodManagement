package com.foodmanagement.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record Promotion(long id, String name, BigDecimal discountPercent,
                        LocalDateTime startsAt, LocalDateTime endsAt, boolean active) {
}
