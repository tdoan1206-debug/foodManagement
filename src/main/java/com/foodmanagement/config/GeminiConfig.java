package com.foodmanagement.config;

import java.time.Duration;
import java.util.function.Function;

/** Optional, process-local Gemini settings. No file or database access. */
public record GeminiConfig(String apiKey, String model, Duration connectTimeout, Duration requestTimeout) {
    public static final String DEFAULT_MODEL = "gemini-3.1-flash-lite";
    public enum Status { READY, MISSING_API_KEY, INVALID }

    public static GeminiConfig fromEnvironment() {
        return fromEnvironment(System::getenv);
    }

    static GeminiConfig fromEnvironment(Function<String, String> lookup) {
        String model = lookup.apply("GEMINI_MODEL");
        return new GeminiConfig(lookup.apply("GEMINI_API_KEY"),
                model == null || model.isBlank() ? DEFAULT_MODEL : model,
                Duration.ofSeconds(5), Duration.ofSeconds(15));
    }

    public Status status() {
        if (apiKey == null || apiKey.isBlank()) return Status.MISSING_API_KEY;
        if (!apiKey.matches("[!-~]+") || model == null || !model.matches("gemini-[a-z0-9][a-z0-9.-]{0,95}")
                || !validTimeout(connectTimeout) || !validTimeout(requestTimeout)) {
            return Status.INVALID;
        }
        return Status.READY;
    }

    private static boolean validTimeout(Duration timeout) {
        return timeout != null && timeout.isPositive() && timeout.compareTo(Duration.ofNanos(Long.MAX_VALUE)) <= 0;
    }

    @Override
    public String toString() {
        return "GeminiConfig[status=" + status() + "]";
    }
}
