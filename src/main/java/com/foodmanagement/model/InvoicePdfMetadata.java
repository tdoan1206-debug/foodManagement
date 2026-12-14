package com.foodmanagement.model;

import java.util.Objects;

/** Current table and cashier names; the database does not keep historical name snapshots. */
public record InvoicePdfMetadata(String tableName, String settledByName) {
    public InvoicePdfMetadata {
        tableName = requireText(tableName, "tableName");
        settledByName = requireText(settledByName, "settledByName");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank.");
        return value;
    }
}
