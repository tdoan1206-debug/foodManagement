package com.foodmanagement.dao;

import org.junit.jupiter.api.Test;
import org.mindrot.jbcrypt.BCrypt;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DemoSeedTest {
    @Test
    void demoAccountPasswordsAreStoredAsValidBcryptHashes() throws IOException {
        String seed = Files.readString(Path.of("database", "seed.sql"));
        Matcher hashes = Pattern.compile("\\(\\d+,\\s*\\d+,\\s*'(admin|nhanvien[1-3])',\\s*'([^']+)'",
                        Pattern.CASE_INSENSITIVE)
                .matcher(seed);
        int accountCount = 0;

        while (hashes.find()) {
            accountCount++;
            assertTrue(BCrypt.checkpw("Demo@123", hashes.group(2)),
                    "Seed password hash should match the documented demo password");
        }

        assertEquals(4, accountCount, "Expected one admin and three staff demo accounts");
    }
}
