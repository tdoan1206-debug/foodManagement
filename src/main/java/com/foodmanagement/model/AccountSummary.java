package com.foodmanagement.model;

import java.time.LocalDateTime;

/** Safe account data for tables and forms; never contains a password hash. */
public record AccountSummary(long id, String username, String fullName, long roleId,
                             String roleCode, String roleName, boolean active,
                             LocalDateTime createdAt) {
}
