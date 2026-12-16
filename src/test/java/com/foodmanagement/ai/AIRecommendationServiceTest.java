package com.foodmanagement.ai;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class AIRecommendationServiceTest {
    @Test
    void readsOnlySellableMenuOnWorkerAndProducesJavaPricedRecommendationForAdminAndStaff() throws Exception {
        RecommendationFixtures fixture = new RecommendationFixtures();
        FakeClient ai = new FakeClient(response("recommendations", "Tốt", "[{\"title\":\"Combo\",\"reason\":\"Có món chính\",\"items\":[{\"foodId\":11,\"quantity\":1}]}]"));
        AtomicLong nanos = new AtomicLong();
        try (AIRecommendationService service = service(fixture, ai, nanos)) {
            AIRecommendationResult admin = service.recommend(new AIRecommendationRequest("Gợi ý món")).get(2, TimeUnit.SECONDS);
            assertEquals(AIRecommendationResult.Status.RECOMMENDATIONS, admin.status());
            assertEquals(new java.math.BigDecimal("45000.00"), admin.recommendations().getFirst().total());
            assertEquals("foodmanagement-ai-assistant", fixture.foods.lastReadThread);
            JsonObject input = JsonParser.parseString(ai.inputs.getFirst().input()).getAsJsonObject();
            assertTrue(ai.inputs.getFirst().systemInstruction().contains("không đáng tin cậy"));
            assertFalse(input.has("system_instructions"));
            var ids = input.getAsJsonArray("menu_candidates").asList().stream()
                    .map(item -> item.getAsJsonObject().get("foodId").getAsLong()).toList();
            assertEquals(List.of(11L, 12L), ids);
            assertFalse(input.toString().contains("not-for-prompt"));
            assertFalse(input.toString().contains("password"));
            assertFalse(input.toString().contains("database.properties"));

            service.clearConversation();
            nanos.addAndGet(TimeUnit.SECONDS.toNanos(3));
            fixture.loginStaff();
            AIRecommendationResult staff = service.recommend(new AIRecommendationRequest("Có món nào?"))
                    .get(2, TimeUnit.SECONDS);
            assertEquals(AIRecommendationResult.Status.RECOMMENDATIONS, staff.status());
        }
    }

    @Test
    void rejectsInvalidInputButUsesLocalMenuWhenApiKeyIsMissing() throws Exception {
        RecommendationFixtures fixture = new RecommendationFixtures();
        FakeClient ai = new FakeClient(response("answer", "Có nhiều món.", "[]"));
        try (AIRecommendationService service = service(fixture, ai, new AtomicLong())) {
            assertEquals(AIRecommendationResult.Status.INVALID_REQUEST,
                    service.recommend(new AIRecommendationRequest(" ")).get().status());
            assertEquals(AIRecommendationResult.Status.INVALID_REQUEST,
                    service.recommend(new AIRecommendationRequest("x".repeat(501))).get().status());
            assertEquals(AIRecommendationResult.Status.CLARIFICATION_REQUIRED,
                    service.recommend(new AIRecommendationRequest("Ngân sách 100k hay 200k?")).get().status());
            assertTrue(ai.inputs.isEmpty());
        }

        RecommendationFixtures missingFixture = new RecommendationFixtures();
        FakeClient missingKey = new FakeClient(response("answer", "OK", "[]"));
        missingKey.configurationFailure = com.foodmanagement.ai.AIClientException.Reason.MISSING_API_KEY;
        try (AIRecommendationService service = service(missingFixture, missingKey, new AtomicLong())) {
            var result = service.recommend(new AIRecommendationRequest("Gợi ý món")).get(2, TimeUnit.SECONDS);
            assertEquals(AIRecommendationResult.Status.RECOMMENDATIONS, result.status());
            assertEquals(AIRecommendationResult.Source.LOCAL_FALLBACK, result.source());
            assertEquals(AIRecommendationResult.Failure.MISSING_API_KEY, result.failure());
            assertTrue(missingKey.inputs.isEmpty());
            assertFalse(result.recommendations().isEmpty());
            assertEquals("foodmanagement-ai-assistant", missingFixture.foods.lastReadThread);
        }

        RecommendationFixtures emptyFixture = new RecommendationFixtures();
        emptyFixture.foods.rows.clear();
        FakeClient unused = new FakeClient(response("answer", "OK", "[]"));
        try (AIRecommendationService service = service(emptyFixture, unused, new AtomicLong())) {
            assertEquals(AIRecommendationResult.Status.NO_ELIGIBLE_ITEMS,
                    service.recommend(new AIRecommendationRequest("Gợi ý món")).get(2, TimeUnit.SECONDS).status());
            assertTrue(unused.inputs.isEmpty());
        }
    }

    @Test
    void enforcesSingleFlightAndCooldownWithoutUnboundedQueueing() throws Exception {
        RecommendationFixtures fixture = new RecommendationFixtures();
        FakeClient ai = new FakeClient(response("answer", "Có món phù hợp.", "[]"));
        ai.next = new CompletableFuture<>();
        AtomicLong nanos = new AtomicLong();
        try (AIRecommendationService service = service(fixture, ai, nanos)) {
            var first = service.recommend(new AIRecommendationRequest("Gợi ý món"));
            assertTrue(ai.started.await(2, TimeUnit.SECONDS));
            assertEquals(AIRecommendationResult.Status.BUSY,
                    service.recommend(new AIRecommendationRequest("Khác")).get().status());
            ai.next.complete(response("answer", "Đã xong.", "[]"));
            assertEquals(AIRecommendationResult.Status.ANSWER, first.get(2, TimeUnit.SECONDS).status());

            assertEquals(AIRecommendationResult.Status.COOLDOWN,
                    service.recommend(new AIRecommendationRequest("Tiếp tục")).get(2, TimeUnit.SECONDS).status());
            assertEquals(1, ai.inputs.size());
            nanos.addAndGet(TimeUnit.SECONDS.toNanos(3));
            assertEquals(AIRecommendationResult.Status.ANSWER,
                    service.recommend(new AIRecommendationRequest("Tiếp tục")).get(2, TimeUnit.SECONDS).status());
            assertEquals(2, ai.inputs.size());
        }
    }

    @Test
    void cancellationLogoutAndAccountInvalidationPreventLateContextWrites() throws Exception {
        RecommendationFixtures fixture = new RecommendationFixtures();
        FakeClient ai = new FakeClient(response("answer", "OK", "[]"));
        ai.next = new CompletableFuture<>();
        CountDownLatch requestCancelled = new CountDownLatch(1);
        ai.next.whenComplete((response, failure) -> {
            if (ai.next.isCancelled()) requestCancelled.countDown();
        });
        AtomicLong nanos = new AtomicLong();
        try (AIRecommendationService service = service(fixture, ai, nanos)) {
            var pending = service.recommend(new AIRecommendationRequest("Câu cũ"));
            assertTrue(ai.started.await(2, TimeUnit.SECONDS));
            fixture.sessions.end();
            assertEquals(AIRecommendationResult.Status.CANCELLED, pending.get(2, TimeUnit.SECONDS).status());
            assertTrue(requestCancelled.await(2, TimeUnit.SECONDS), "Logout should cancel the active client future");
            assertTrue(ai.next.isCancelled());

            fixture.sessions.start(new com.foodmanagement.security.UserSession(1, "admin", "Admin",
                    com.foodmanagement.security.RoleCode.ADMIN));
            nanos.addAndGet(TimeUnit.SECONDS.toNanos(3));
            ai.next = new CompletableFuture<>();
            ai.started = new CountDownLatch(1);
            var disabled = service.recommend(new AIRecommendationRequest("Không được lưu"));
            assertTrue(ai.started.await(2, TimeUnit.SECONDS));
            fixture.accounts.active = false;
            ai.next.complete(response("answer", "Không hợp lệ", "[]"));
            assertEquals(AIRecommendationResult.Status.CANCELLED, disabled.get(2, TimeUnit.SECONDS).status());
            assertTrue(fixture.sessions.current().isEmpty());
        }
    }

    @Test
    void bindsSixTurnsToCurrentSessionAndClearsHistoryOnNewConversation() throws Exception {
        RecommendationFixtures fixture = new RecommendationFixtures();
        FakeClient ai = new FakeClient(response("answer", "Đã hiểu.", "[]"));
        AtomicLong nanos = new AtomicLong();
        try (AIRecommendationService service = service(fixture, ai, nanos)) {
            for (int turn = 0; turn < 8; turn++) {
                if (turn > 0) nanos.addAndGet(TimeUnit.SECONDS.toNanos(3));
                var result = service.recommend(new AIRecommendationRequest("turn-" + turn)).get(2, TimeUnit.SECONDS);
                assertEquals(AIRecommendationResult.Status.ANSWER, result.status());
            }
            JsonObject lastRequest = JsonParser.parseString(ai.inputs.get(7).input()).getAsJsonObject();
            var history = lastRequest.getAsJsonArray("conversation_history");
            assertEquals(12, history.size());
            assertFalse(history.toString().contains("turn-0"));
            assertTrue(history.toString().contains("turn-1"));

            service.startNewConversation();
            nanos.addAndGet(TimeUnit.SECONDS.toNanos(3));
            service.recommend(new AIRecommendationRequest("fresh start")).get(2, TimeUnit.SECONDS);
            JsonObject fresh = JsonParser.parseString(ai.inputs.get(8).input()).getAsJsonObject();
            assertEquals(0, fresh.getAsJsonArray("conversation_history").size());

            nanos.addAndGet(TimeUnit.SECONDS.toNanos(3));
            service.recommend(new AIRecommendationRequest("admin-only context")).get(2, TimeUnit.SECONDS);
            fixture.loginStaff();
            nanos.addAndGet(TimeUnit.SECONDS.toNanos(3));
            service.recommend(new AIRecommendationRequest("new staff session")).get(2, TimeUnit.SECONDS);
            JsonObject staffRequest = JsonParser.parseString(ai.inputs.get(10).input()).getAsJsonObject();
            assertEquals(0, staffRequest.getAsJsonArray("conversation_history").size());
        }
    }

    @Test
    void unauthenticatedUsersAreRejectedAndServiceErrorsAreSafeAndClassified() throws Exception {
        RecommendationFixtures fixture = new RecommendationFixtures();
        FakeClient ai = new FakeClient(response("answer", "unused", "[]"));
        try (AIRecommendationService service = service(fixture, ai, new AtomicLong())) {
            fixture.sessions.end();
            assertEquals(AIRecommendationResult.Status.UNAUTHENTICATED,
                    service.recommend(new AIRecommendationRequest("Gợi ý")).get().status());
            assertTrue(ai.inputs.isEmpty());

            fixture.sessions.start(new com.foodmanagement.security.UserSession(1, "admin", "Admin",
                    com.foodmanagement.security.RoleCode.ADMIN));
            ai.next = CompletableFuture.failedFuture(new AIClientException(AIClientException.Reason.TIMEOUT));
            var timeout = service.recommend(new AIRecommendationRequest("Gợi ý")).get(2, TimeUnit.SECONDS);
            assertEquals(AIRecommendationResult.Status.RECOMMENDATIONS, timeout.status());
            assertEquals(AIRecommendationResult.Source.LOCAL_FALLBACK, timeout.source());
            assertEquals(AIRecommendationResult.Failure.TIMEOUT, timeout.failure());
            assertFalse(timeout.message().contains("Exception"));
            assertFalse(timeout.message().contains("stack"));
            assertFalse(timeout.message().contains("raw transport diagnostic"));
            assertEquals(1, ai.inputs.size());
        }
    }

    @Test
    void fallsBackOnTypedProviderFailuresWithoutRetryingGemini() throws Exception {
        for (AIClientException.Reason reason : List.of(AIClientException.Reason.AUTHENTICATION,
                AIClientException.Reason.RATE_LIMITED, AIClientException.Reason.SERVICE_UNAVAILABLE,
                AIClientException.Reason.NOT_FOUND, AIClientException.Reason.HTTP_ERROR,
                AIClientException.Reason.INVALID_REQUEST, AIClientException.Reason.TIMEOUT,
                AIClientException.Reason.NETWORK, AIClientException.Reason.EMPTY_RESPONSE,
                AIClientException.Reason.INVALID_RESPONSE, AIClientException.Reason.RESPONSE_TOO_LARGE,
                AIClientException.Reason.NO_CONTENT)) {
            RecommendationFixtures fixture = new RecommendationFixtures();
            FakeClient ai = new FakeClient(response("answer", "unused", "[]"));
            ai.next = CompletableFuture.failedFuture(new AIClientException(reason));
            try (AIRecommendationService service = service(fixture, ai, new AtomicLong())) {
                AIRecommendationResult result = service.recommend(new AIRecommendationRequest("Gợi ý món"))
                        .get(2, TimeUnit.SECONDS);
                assertEquals(AIRecommendationResult.Status.RECOMMENDATIONS, result.status(), reason.name());
                assertEquals(AIRecommendationResult.Source.LOCAL_FALLBACK, result.source(), reason.name());
                assertEquals(1, ai.inputs.size(), reason.name());
                assertEquals(2, fixture.foods.reads, reason.name());
            }
        }
    }

    @Test
    void doesNotFallbackForCancellationInvalidSessionOrUnavailableDatabase() throws Exception {
        RecommendationFixtures cancelledFixture = new RecommendationFixtures();
        FakeClient cancelled = new FakeClient(response("answer", "unused", "[]"));
        cancelled.next = CompletableFuture.failedFuture(new AIClientException(AIClientException.Reason.CANCELLED));
        try (AIRecommendationService service = service(cancelledFixture, cancelled, new AtomicLong())) {
            var result = service.recommend(new AIRecommendationRequest("Gợi ý món")).get(2, TimeUnit.SECONDS);
            assertEquals(AIRecommendationResult.Status.CANCELLED, result.status());
            assertEquals(AIRecommendationResult.Source.NONE, result.source());
            assertEquals(1, cancelledFixture.foods.reads);
            assertEquals(1, cancelled.inputs.size());
        }

        RecommendationFixtures databaseFixture = new RecommendationFixtures();
        databaseFixture.foods.readFailure = new java.sql.SQLException("database offline");
        FakeClient unused = new FakeClient(response("answer", "unused", "[]"));
        try (AIRecommendationService service = service(databaseFixture, unused, new AtomicLong())) {
            var result = service.recommend(new AIRecommendationRequest("Gợi ý món")).get(2, TimeUnit.SECONDS);
            assertEquals(AIRecommendationResult.Status.SERVICE_ERROR, result.status());
            assertEquals(AIRecommendationResult.Failure.DATABASE_UNAVAILABLE, result.failure());
            assertEquals(AIRecommendationResult.Source.NONE, result.source());
            assertTrue(unused.inputs.isEmpty());
        }
    }

    @Test
    void invalidStructuredOutputAndUnknownFoodIdUseValidatedLocalSuggestions() throws Exception {
        for (AIClient.Response response : List.of(
                new AIClient.Response(new JsonObject()),
                response("recommendations", "Sai", "[{\"title\":\"Món\",\"reason\":\"Tốt\","
                        + "\"items\":[{\"foodId\":999,\"quantity\":1}]}]"))) {
            RecommendationFixtures fixture = new RecommendationFixtures();
            FakeClient ai = new FakeClient(response("answer", "unused", "[]"));
            ai.next = CompletableFuture.completedFuture(response);
            try (AIRecommendationService service = service(fixture, ai, new AtomicLong())) {
                var result = service.recommend(new AIRecommendationRequest("Gợi ý món")).get(2, TimeUnit.SECONDS);
                assertEquals(AIRecommendationResult.Status.RECOMMENDATIONS, result.status());
                assertEquals(AIRecommendationResult.Source.LOCAL_FALLBACK, result.source());
                assertEquals(1, ai.inputs.size());
            }
        }
    }

    @Test
    void dietarySafetyClarificationAlsoAppliesToAContinuationAndNeverCallsGemini() throws Exception {
        RecommendationFixtures fixture = new RecommendationFixtures();
        FakeClient ai = new FakeClient(response("answer", "Không sử dụng cho yêu cầu dị ứng.", "[]"));
        AtomicLong nanos = new AtomicLong();
        try (AIRecommendationService service = service(fixture, ai, nanos)) {
            AIRecommendationResult first = service.recommend(new AIRecommendationRequest(
                    "Món này có an toàn với dị ứng đậu phộng không?")).get(2, TimeUnit.SECONDS);
            assertEquals(AIRecommendationResult.Status.CLARIFICATION_REQUIRED, first.status());
            assertEquals(0, ai.inputs.size());

            nanos.addAndGet(TimeUnit.SECONDS.toNanos(3));
            AIRecommendationResult continuation = service.recommend(new AIRecommendationRequest(
                    "Gợi ý món khác")).get(2, TimeUnit.SECONDS);
            assertEquals(AIRecommendationResult.Status.CLARIFICATION_REQUIRED, continuation.status());
            assertEquals(AIRecommendationResult.Source.LOCAL_FALLBACK, continuation.source());
            assertEquals(0, ai.inputs.size(), "An unresolved dietary constraint must remain outside Gemini.");
        }
    }

    @Test
    void cancelReturnedFutureCancelsUnderlyingRequest() throws Exception {
        RecommendationFixtures fixture = new RecommendationFixtures();
        FakeClient ai = new FakeClient(response("answer", "OK", "[]"));
        ai.next = new CompletableFuture<>();
        CountDownLatch requestCancelled = new CountDownLatch(1);
        ai.next.whenComplete((response, failure) -> {
            if (ai.next.isCancelled()) requestCancelled.countDown();
        });
        try (AIRecommendationService service = service(fixture, ai, new AtomicLong())) {
            var pending = service.recommend(new AIRecommendationRequest("Gợi ý món"));
            assertTrue(ai.started.await(2, TimeUnit.SECONDS));
            assertTrue(pending.cancel(true));
            assertTrue(requestCancelled.await(2, TimeUnit.SECONDS), "The underlying AI future should be cancelled");
            assertTrue(ai.next.isCancelled());
            assertFalse(service.isBusy());
        }
    }

    @Test
    void clearingConversationCancelsPendingRequestAndDoesNotSaveItsResponse() throws Exception {
        RecommendationFixtures fixture = new RecommendationFixtures();
        FakeClient ai = new FakeClient(response("answer", "OK", "[]"));
        ai.next = new CompletableFuture<>();
        CountDownLatch requestCancelled = new CountDownLatch(1);
        ai.next.whenComplete((response, failure) -> {
            if (ai.next.isCancelled()) requestCancelled.countDown();
        });
        AtomicLong nanos = new AtomicLong();
        try (AIRecommendationService service = service(fixture, ai, nanos)) {
            var pending = service.recommend(new AIRecommendationRequest("pending context"));
            assertTrue(ai.started.await(2, TimeUnit.SECONDS));
            service.clearConversation();
            assertEquals(AIRecommendationResult.Status.CANCELLED, pending.get(2, TimeUnit.SECONDS).status());
            assertTrue(requestCancelled.await(2, TimeUnit.SECONDS),
                    "The underlying request should be cancelled when the conversation is cleared.");
            assertTrue(ai.next.isCancelled());

            nanos.addAndGet(TimeUnit.SECONDS.toNanos(3));
            ai.next = CompletableFuture.completedFuture(response("answer", "Fresh", "[]"));
            ai.started = new CountDownLatch(1);
            service.recommend(new AIRecommendationRequest("fresh")).get(2, TimeUnit.SECONDS);
            JsonObject fresh = JsonParser.parseString(ai.inputs.get(1).input()).getAsJsonObject();
            assertEquals(0, fresh.getAsJsonArray("conversation_history").size());
        }
    }

    private static AIRecommendationService service(RecommendationFixtures fixture, FakeClient ai, AtomicLong nanos) {
        ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, "foodmanagement-ai-assistant"); thread.setDaemon(true); return thread;
        });
        Clock clock = Clock.fixed(RecommendationFixtures.NOW.atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        return new AIRecommendationService(fixture.foodService, fixture.categoryService, fixture.accounts,
                fixture.sessions, ai, new com.foodmanagement.service.OrderPricingService(), clock, nanos::get, worker);
    }

    private static AIClient.Response response(String kind, String message, String options) {
        String json = "{\"kind\":\"" + kind + "\",\"message\":\"" + message
                + "\",\"recommendations\":" + options + "}";
        return new AIClient.Response(JsonParser.parseString(json).getAsJsonObject());
    }

    private static final class FakeClient implements AIClient {
        final List<AIClient.Request> inputs = new java.util.concurrent.CopyOnWriteArrayList<>();
        volatile CompletableFuture<Response> next;
        volatile AIClientException.Reason configurationFailure;
        volatile CountDownLatch started = new CountDownLatch(1);
        FakeClient(Response response) { next = CompletableFuture.completedFuture(response); }
        @Override public CompletableFuture<Response> generate(Request request) {
            inputs.add(request); started.countDown(); return next;
        }
        @Override public java.util.Optional<AIClientException.Reason> configurationFailure() {
            return java.util.Optional.ofNullable(configurationFailure);
        }
    }
}
