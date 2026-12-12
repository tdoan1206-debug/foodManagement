package com.foodmanagement.dao;

/** Result of updating descriptive table fields while retaining its service state. */
public enum RestaurantTableUpdateResult {
    UPDATED,
    NOT_FOUND,
    INACTIVE_WITH_OPEN_ORDER
}
