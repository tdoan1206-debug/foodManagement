package com.foodmanagement.security;

import org.mindrot.jbcrypt.BCrypt;

import java.nio.charset.StandardCharsets;

/** BCrypt helper compatible with the project's seeded cost-10 hashes. */
public final class PasswordHasher {
    public static final int MIN_PASSWORD_LENGTH = 8;
    public static final int MAX_BCRYPT_BYTES = 72;
    private static final int COST = 10;

    public String hash(String password) {
        validateNewPassword(password);
        return BCrypt.hashpw(password, BCrypt.gensalt(COST));
    }

    public boolean verify(String password, String hash) {
        if (password == null || hash == null || !isBcryptHash(hash)
                || password.getBytes(StandardCharsets.UTF_8).length > MAX_BCRYPT_BYTES) {
            return false;
        }
        try {
            return BCrypt.checkpw(password, hash);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    public static void validateNewPassword(String password) {
        if (password == null || password.codePointCount(0, password.length()) < MIN_PASSWORD_LENGTH
                || password.getBytes(StandardCharsets.UTF_8).length > MAX_BCRYPT_BYTES) {
            throw new IllegalArgumentException("Mật khẩu phải có ít nhất 8 ký tự và không vượt quá giới hạn 72 byte của BCrypt.");
        }
    }

    private static boolean isBcryptHash(String hash) {
        return hash.matches("\\$2[aby]\\$([0-9]|1[0-9]|2[0-9]|3[01])\\$[./A-Za-z0-9]{53}");
    }
}
