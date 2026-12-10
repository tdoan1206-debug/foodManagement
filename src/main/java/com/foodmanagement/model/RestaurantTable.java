package com.foodmanagement.model;

import java.time.LocalDateTime;

/** Occupancy is derived from an OPEN order, avoiding a second status source of truth. */
public record RestaurantTable(long id, String name, int capacity, String note,
                              boolean active, boolean occupied, LocalDateTime createdAt) {
}
