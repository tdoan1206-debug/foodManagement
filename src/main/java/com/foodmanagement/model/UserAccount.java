package com.foodmanagement.model;

import java.time.LocalDateTime;

public record UserAccount(long id, long roleId, String username, String passwordHash,
                          String fullName, boolean active, LocalDateTime createdAt) {
}
