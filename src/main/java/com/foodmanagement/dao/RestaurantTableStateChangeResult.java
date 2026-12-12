package com.foodmanagement.dao;

/** Result of an atomic table activation-state change. */
public enum RestaurantTableStateChangeResult {
    CHANGED,
    NOT_FOUND,
    ALREADY_IN_STATE,
    HAS_OPEN_ORDER,
    INACTIVE_WITH_OPEN_ORDER
}
