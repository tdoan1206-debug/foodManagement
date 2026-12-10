package com.foodmanagement.model;

import java.time.LocalDateTime;

public record FoodOrder(long id, long tableId, long createdBy, OrderStatus status,
                        LocalDateTime openedAt, LocalDateTime closedAt) {
}
