package com.foodmanagement.model;

import java.time.LocalDateTime;

public record UserAccount(long id, long roleId, String username, String passwordHash,
                          String fullName, boolean active, LocalDateTime createdAt) {
    @Override
    public String toString() {
        return "UserAccount[id=" + id + ", roleId=" + roleId + ", username=" + username
                + ", passwordHash=[REDACTED], fullName=" + fullName + ", active=" + active
                + ", createdAt=" + createdAt + "]";
    }
}
