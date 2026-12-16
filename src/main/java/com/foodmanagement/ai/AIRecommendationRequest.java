package com.foodmanagement.ai;

/** User text only; authenticated identity is captured internally from SessionManager. */
public record AIRecommendationRequest(String message) { }
