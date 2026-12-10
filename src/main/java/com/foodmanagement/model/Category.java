package com.foodmanagement.model;

import java.time.LocalDateTime;

public record Category(long id, String name, String description, boolean active, LocalDateTime createdAt) {
}
