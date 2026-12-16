package com.foodmanagement.ai;

import java.util.concurrent.CompletableFuture;

/** UI-facing operations of the recommendation backend. */
public interface AIRecommendationGateway {
    int MAX_USER_CODE_POINTS = 500;
    CompletableFuture<AIRecommendationResult> recommend(AIRecommendationRequest request);
    boolean isBusy();
    void clearConversation();
    boolean cancelCurrentRequest();
}
