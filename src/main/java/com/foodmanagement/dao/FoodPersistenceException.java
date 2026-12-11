package com.foodmanagement.dao;

import java.sql.SQLException;

/** A persistence outcome that the service translates into a business message. */
public final class FoodPersistenceException extends SQLException {
    private static final long serialVersionUID = 1L;

    public enum Reason {
        FOOD_NOT_FOUND,
        CATEGORY_NOT_FOUND,
        CATEGORY_INACTIVE,
        FOOD_CHANGED,
        ORDER_REFERENCED
    }

    private final Reason reason;

    public FoodPersistenceException(Reason reason) {
        super(reason.name(), "45000");
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
