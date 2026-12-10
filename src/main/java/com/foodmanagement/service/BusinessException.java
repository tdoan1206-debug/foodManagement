package com.foodmanagement.service;

/** Expected validation or policy failure safe to show to the user. */
public final class BusinessException extends RuntimeException {
    public BusinessException(String message) {
        super(message);
    }
}
