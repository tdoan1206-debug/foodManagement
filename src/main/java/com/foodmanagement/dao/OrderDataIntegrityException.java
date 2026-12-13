package com.foodmanagement.dao;

/** Indicates stored order facts violate a constraint expected by the application. */
public final class OrderDataIntegrityException extends RuntimeException {
    public OrderDataIntegrityException(String message) {
        super(message);
    }
}
