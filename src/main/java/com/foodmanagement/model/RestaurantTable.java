package com.foodmanagement.model;

import java.time.LocalDateTime;

/** Occupancy is derived from an OPEN order, avoiding a second status source of truth. */
public record RestaurantTable(long id, String name, int capacity, String note,
                              boolean active, boolean occupied, LocalDateTime createdAt) {
    /** The persisted activity flag takes precedence; occupied remains available to expose inconsistent data. */
    public RestaurantTableStatus serviceStatus() {
        if (!active) return RestaurantTableStatus.INACTIVE;
        return occupied ? RestaurantTableStatus.OCCUPIED : RestaurantTableStatus.AVAILABLE;
    }

    /** Returns the underlying OPEN-order fact, including for an inactive table with inconsistent data. */
    public boolean hasOpenOrder() {
        return occupied;
    }

    /** True when the row has an OPEN order even though the table has been deactivated. */
    public boolean hasInactiveOpenOrder() {
        return !active && occupied;
    }
}
