package com.foodmanagement.dao;

import com.foodmanagement.model.FoodOrder;

/** Result of atomically opening a table's current order or creating one. */
public record OrderOpenResult(Status status, FoodOrder order) {
    public enum Status {
        CREATED,
        EXISTING,
        TABLE_NOT_FOUND,
        TABLE_INACTIVE,
        INACTIVE_WITH_OPEN_ORDER,
        MULTIPLE_OPEN_ORDERS
    }

    public OrderOpenResult {
        if ((status == Status.CREATED || status == Status.EXISTING) != (order != null)) {
            throw new IllegalArgumentException("Only a created or existing order result contains an order.");
        }
    }
}
