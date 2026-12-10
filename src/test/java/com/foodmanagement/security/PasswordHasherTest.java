package com.foodmanagement.security;

import org.junit.jupiter.api.Test;
import com.foodmanagement.model.UserAccount;

import static org.junit.jupiter.api.Assertions.*;

class PasswordHasherTest {
    private final PasswordHasher passwords = new PasswordHasher();

    @Test
    void hashesAndVerifiesWithSeedCompatibleBcrypt() {
        String hash = passwords.hash("Demo@123");
        assertTrue(hash.matches("\\$2[aby]\\$10\\$[./A-Za-z0-9]{53}"));
        assertTrue(passwords.verify("Demo@123", hash));
        assertFalse(passwords.verify("wrong-pass", hash));
    }

    @Test
    void malformedHashesAndPasswordsOverBcryptByteLimitFailSafely() {
        assertFalse(passwords.verify("Demo@123", "not-a-hash"));
        assertFalse(passwords.verify("é".repeat(37), passwords.hash("Demo@123")));
        assertThrows(IllegalArgumentException.class, () -> passwords.hash("short"));
        assertThrows(IllegalArgumentException.class, () -> passwords.hash("é".repeat(37)));
        assertThrows(IllegalArgumentException.class, () -> passwords.hash("😀".repeat(4)));
        assertNotNull(passwords.hash("é".repeat(36)), "A password at exactly 72 UTF-8 bytes should be accepted");
    }

    @Test
    void userAccountTextRepresentationRedactsPasswordHash() {
        String hash = passwords.hash("Demo@123");
        UserAccount user = new UserAccount(1, 1, "admin", hash, "Admin", true, null);
        assertFalse(user.toString().contains(hash));
        assertTrue(user.toString().contains("[REDACTED]"));
    }
}
