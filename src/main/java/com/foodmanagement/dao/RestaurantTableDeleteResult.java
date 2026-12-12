package com.foodmanagement.dao;

/** Result of attempting to hard-delete an unreferenced table. */
public enum RestaurantTableDeleteResult {
    DELETED,
    NOT_FOUND,
    HAS_OPEN_ORDER,
    INACTIVE_WITH_OPEN_ORDER,
    HAS_ORDER_HISTORY
}
