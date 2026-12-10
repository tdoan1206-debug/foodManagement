package com.foodmanagement.security;

import java.util.Locale;

public enum RoleCode {
    ADMIN,
    STAFF;

    public static RoleCode from(String code) {
        if (code == null) {
            throw new IllegalArgumentException("Vai trò không hợp lệ.");
        }
        try {
            return valueOf(code.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Vai trò không hợp lệ.");
        }
    }
}
