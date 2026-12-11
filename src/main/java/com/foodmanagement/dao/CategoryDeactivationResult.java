package com.foodmanagement.dao;

/** Result of atomically checking for available foods and deactivating a category. */
public enum CategoryDeactivationResult {
    DEACTIVATED,
    NOT_FOUND,
    HAS_AVAILABLE_FOODS
}
