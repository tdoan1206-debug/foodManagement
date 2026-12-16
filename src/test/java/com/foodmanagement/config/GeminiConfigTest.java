package com.foodmanagement.config;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static com.foodmanagement.config.GeminiConfig.Status.*;
import static org.junit.jupiter.api.Assertions.*;

class GeminiConfigTest {
    private static final String FAKE = UUID.randomUUID().toString();

    @Test
    void readsOnlyTheExpectedEnvironmentNamesAndUsesVerifiedDefaults() {
        GeminiConfig config = GeminiConfig.fromEnvironment(name -> switch (name) {
            case "GEMINI_API_KEY" -> FAKE;
            case "GEMINI_MODEL" -> null;
            default -> throw new AssertionError("Unexpected environment variable");
        });
        assertEquals(READY, config.status());
        assertTrue(FAKE.equals(config.apiKey()));
        assertEquals("gemini-3.1-flash-lite", config.model());
        assertEquals(Duration.ofSeconds(5), config.connectTimeout());
        assertEquals(Duration.ofSeconds(15), config.requestTimeout());
    }

    @Test
    void absentAndBlankKeysLeaveTheClientUnconfigured() {
        assertEquals(MISSING_API_KEY, GeminiConfig.fromEnvironment(name -> null).status());
        assertEquals(MISSING_API_KEY, GeminiConfig.fromEnvironment(name -> "  ").status());
    }

    @Test
    void acceptsExplicitModelAndDefaultsBlankModel() {
        var settings = Map.of("GEMINI_API_KEY", FAKE, "GEMINI_MODEL", "gemini-3.6-flash");
        GeminiConfig configured = GeminiConfig.fromEnvironment(settings::get);
        assertEquals(READY, configured.status());
        assertEquals("gemini-3.6-flash", configured.model());
        assertEquals(GeminiConfig.DEFAULT_MODEL, GeminiConfig.fromEnvironment(
                Map.of("GEMINI_API_KEY", FAKE, "GEMINI_MODEL", " ")::get).model());
    }

    @Test
    void emptyModelUsesDefaultAndInvalidNamesAreRejected() {
        assertEquals(GeminiConfig.DEFAULT_MODEL, GeminiConfig.fromEnvironment(Map.of(
                "GEMINI_API_KEY", FAKE, "GEMINI_MODEL", "")::get).model());
        for (String model : new String[]{"not-a-model", "gemini-../other"}) {
            var config = GeminiConfig.fromEnvironment(Map.of(
                    "GEMINI_API_KEY", FAKE, "GEMINI_MODEL", model)::get);
            assertEquals(INVALID, config.status());
        }
    }

    @Test
    void rejectsInvalidTimeoutsForEitherSetting() {
        Duration valid = Duration.ofSeconds(1);
        for (Duration bad : new Duration[]{null, Duration.ZERO, Duration.ofMillis(-1), Duration.ofSeconds(Long.MAX_VALUE)}) {
            assertEquals(INVALID, new GeminiConfig(FAKE, GeminiConfig.DEFAULT_MODEL, bad, valid).status());
            assertEquals(INVALID, new GeminiConfig(FAKE, GeminiConfig.DEFAULT_MODEL, valid, bad).status());
        }
    }

    @Test
    void invalidHeadersAndModelsAreRejectedWithoutEchoingValues() {
        for (String key : new String[]{FAKE, FAKE + "\r\nOther: value", FAKE + " value"}) {
            GeminiConfig config = GeminiConfig.fromEnvironment(Map.of("GEMINI_API_KEY", key)::get);
            assertEquals(key.equals(FAKE) ? READY : INVALID, config.status());
            assertFalse(config.toString().contains(FAKE));
        }
        for (String model : new String[]{"https://example.invalid", "gemini-../other", "gemini-x?key=" + FAKE}) {
            var config = GeminiConfig.fromEnvironment(Map.of("GEMINI_API_KEY", FAKE, "GEMINI_MODEL", model)::get);
            assertEquals(INVALID, config.status());
            assertFalse(config.toString().contains(FAKE));
        }
    }
}
