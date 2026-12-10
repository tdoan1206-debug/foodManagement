package com.foodmanagement.model;

/** A user and the role loaded with it for authentication. */
public record UserAccountDetails(UserAccount user, Role role) {
}
