package com.foodmanagement.dao;

import com.foodmanagement.model.OrderDetail;

/** Outcome of adding or safely merging a food line on an OPEN order. */
public record OrderItemAddResult(Status status, OrderDetail detail) {
    public enum Status {
        ADDED,
        MERGED,
        ORDER_NOT_FOUND,
        TABLE_NOT_FOUND,
        TABLE_INACTIVE,
        ORDER_NOT_OPEN,
        ORDER_TABLE_CHANGED,
        FOOD_NOT_FOUND,
        FOOD_NOT_AVAILABLE,
        CATEGORY_NOT_FOUND,
        CATEGORY_INACTIVE,
        FOOD_CATEGORY_CHANGED,
        QUANTITY_LIMIT,
        MONEY_LIMIT
    }

    public OrderItemAddResult {
        if ((status == Status.ADDED || status == Status.MERGED) != (detail != null)) {
            throw new IllegalArgumentException("Only a successful add result contains an order detail.");
        }
    }
}
