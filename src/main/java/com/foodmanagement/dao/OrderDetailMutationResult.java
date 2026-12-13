package com.foodmanagement.dao;

import com.foodmanagement.model.OrderDetail;

import java.util.Objects;

/** Outcome of an atomic change to one OPEN order detail. */
public record OrderDetailMutationResult(Status status, OrderDetail detail) {
    public enum Status {
        UPDATED,
        DELETED,
        ORDER_NOT_FOUND,
        TABLE_NOT_FOUND,
        TABLE_INACTIVE,
        ORDER_NOT_OPEN,
        ORDER_TABLE_CHANGED,
        DETAIL_NOT_FOUND,
        DETAIL_NOT_IN_ORDER,
        MINIMUM_QUANTITY,
        QUANTITY_LIMIT,
        FOOD_NOT_FOUND,
        CATEGORY_NOT_FOUND,
        CATEGORY_INACTIVE,
        FOOD_NOT_AVAILABLE,
        FOOD_CATEGORY_CHANGED,
        FOOD_SNAPSHOT_CHANGED,
        MONEY_LIMIT
    }

    public OrderDetailMutationResult {
        Objects.requireNonNull(status, "status");
        if ((status == Status.UPDATED) != (detail != null)) {
            throw new IllegalArgumentException("Only an updated result contains an order detail.");
        }
        if (status == Status.DELETED && detail != null) {
            throw new IllegalArgumentException("A deleted result cannot contain an order detail.");
        }
    }
}
