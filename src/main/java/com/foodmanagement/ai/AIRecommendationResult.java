package com.foodmanagement.ai;

import java.util.List;
import java.util.Objects;

public record AIRecommendationResult(Status status, Source source, String message,
                                     List<AIRecommendationOption> recommendations,
                                     List<String> warnings, Failure failure) {
    public AIRecommendationResult {
        Objects.requireNonNull(status);
        Objects.requireNonNull(source);
        Objects.requireNonNull(message);
        recommendations = List.copyOf(recommendations);
        warnings = List.copyOf(warnings);
    }

    public enum Status {
        ANSWER, RECOMMENDATIONS, NO_MATCH, CLARIFICATION_REQUIRED, NO_ELIGIBLE_ITEMS,
        INVALID_REQUEST, UNAUTHENTICATED, BUSY, COOLDOWN, SERVICE_ERROR, CANCELLED
    }

    public enum Source { NONE, GEMINI, LOCAL_FALLBACK }

    public enum Failure {
        MISSING_API_KEY, INVALID_CONFIGURATION, INVALID_SESSION, TIMEOUT, NETWORK,
        RATE_LIMITED, SERVICE_UNAVAILABLE, INVALID_RESPONSE, VALIDATION_FAILED,
        PROVIDER_AUTHENTICATION, PROVIDER_ERROR, DATABASE_UNAVAILABLE, MENU_METADATA_UNAVAILABLE,
        REQUEST_IN_PROGRESS, COOLDOWN, CANCELLED, OTHER
    }
}
