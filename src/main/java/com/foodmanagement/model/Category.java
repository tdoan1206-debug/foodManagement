package com.foodmanagement.model;

import java.time.LocalDateTime;

public record Category(long id, String name, String description, String imagePath, boolean active, LocalDateTime createdAt) {
    public Category(long id, String name, String description, boolean active, LocalDateTime createdAt) {
        this(id, name, description, null, active, createdAt);
    }
}
