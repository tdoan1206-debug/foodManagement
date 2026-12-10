package com.foodmanagement.security;

/** Minimal authenticated identity; deliberately excludes credentials and hashes. */
public record UserSession(long accountId, String username, String fullName, RoleCode role) {
}
