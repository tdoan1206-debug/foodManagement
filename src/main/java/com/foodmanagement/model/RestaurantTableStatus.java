package com.foodmanagement.model;

/** Service status derived from the table activity flag and its OPEN orders. */
public enum RestaurantTableStatus {
    AVAILABLE,
    OCCUPIED,
    INACTIVE
}
