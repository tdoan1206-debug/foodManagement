package com.foodmanagement.dao;

import com.foodmanagement.ai.AIClient;
import com.foodmanagement.ai.AIRecommendationRequest;
import com.foodmanagement.ai.AIRecommendationResult;
import com.foodmanagement.ai.AIRecommendationService;
import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.model.RestaurantTable;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.service.AuthenticationService;
import com.foodmanagement.service.CategoryService;
import com.foodmanagement.service.FoodService;
import com.foodmanagement.service.PromotionService;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class AIRecommendationIntegrationTest {
    @Test
    void realTestDatabaseMenuAndPromotionAreValidatedWithoutTouchingPosRows() throws Exception {
        Assumptions.assumeTrue(Boolean.getBoolean("foodmanagement.integrationTest")
                        && com.foodmanagement.config.TestDatabaseSettings.isConfigured(),
                "Enable integration tests with database-test.properties.");

        UserAccountDao accounts = new UserAccountDao();
        SessionManager sessions = new SessionManager();
        new AuthenticationService(accounts, sessions, new PasswordHasher()).login("admin", "Demo@123");
        FoodDao foodDao = new FoodDao();
        CategoryDao categoryDao = new CategoryDao();
        PromotionDao promotionDao = new PromotionDao();
        FoodService foods = new FoodService(foodDao, categoryDao, promotionDao, accounts, sessions);
        CategoryService categories = new CategoryService(categoryDao, accounts, sessions);
        PromotionService promotions = new PromotionService(promotionDao, accounts, sessions);
        FakeAI fake = new FakeAI();
        long[] tempIds = new long[2];
        long[] fixtureOrderId = new long[1];
        String marker = "ai_it_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        LocalDateTime start = LocalDateTime.now().minusMinutes(1);
        LocalDateTime end = LocalDateTime.now().plusHours(1);
        PosSnapshot before = posSnapshot();
        List<RestaurantTable> tablesBefore = new RestaurantTableDao().findAll();

        try {
            var activeCategory = categories.findActiveForSales().stream().findFirst().orElseThrow();
            long promoId = promotions.create(marker, new BigDecimal("20.00"), start, end, true).id();
            tempIds[1] = promoId;
            var testFood = foods.create(marker, activeCategory.id(), new BigDecimal("12345.67"),
                    "fixture dành riêng cho integration test", null, promoId, true);
            tempIds[0] = testFood.id();
            fake.targetFoodId = testFood.id();
            fake.queue.add(CompletableFuture.completedFuture(recommendation(testFood.id(), 2)));
            fake.queue.add(new CompletableFuture<>());
            AtomicLong nanos = new AtomicLong();
            try (AIRecommendationService assistant = new AIRecommendationService(foods, categories, accounts,
                    sessions, fake, new com.foodmanagement.service.OrderPricingService(),
                    java.time.Clock.systemDefaultZone(), nanos::get,
                    java.util.concurrent.Executors.newSingleThreadExecutor(task -> {
                        Thread thread = new Thread(task, "foodmanagement-ai-integration");
                        thread.setDaemon(true);
                        return thread;
                    }))) {
                AIRecommendationResult valid = assistant.recommend(new AIRecommendationRequest("Gợi ý món khuyến mại"))
                        .get(10, TimeUnit.SECONDS);
                assertEquals(AIRecommendationResult.Status.RECOMMENDATIONS, valid.status());
                var option = valid.recommendations().getFirst();
                assertEquals(new BigDecimal("24691.34"), option.subtotal());
                assertEquals(new BigDecimal("4938.27"), option.discountAmount());
                assertEquals(new BigDecimal("19753.07"), option.total());
                assertEquals(marker, option.items().getFirst().promotionName());
                assertTrue(fake.inputs.getFirst().input().contains(marker));

                nanos.addAndGet(Duration.ofSeconds(3).toNanos());
                fake.started = new java.util.concurrent.CountDownLatch(1);
                var pending = assistant.recommend(new AIRecommendationRequest("Gợi ý lại"));
                assertTrue(fake.started.await(5, TimeUnit.SECONDS));
                foods.stopSelling(testFood.id());
                fake.pending.complete(recommendation(testFood.id(), 1));
                AIRecommendationResult stale = pending.get(10, TimeUnit.SECONDS);
                assertEquals(AIRecommendationResult.Status.RECOMMENDATIONS, stale.status());
                assertEquals(AIRecommendationResult.Source.LOCAL_FALLBACK, stale.source());
                assertEquals(AIRecommendationResult.Failure.VALIDATION_FAILED, stale.failure());
                assertTrue(stale.recommendations().stream().flatMap(row -> row.items().stream())
                        .noneMatch(row -> row.foodId() == testFood.id()),
                        "Fallback must use the refreshed menu after the recommended food stops selling.");
            }

            MissingKeyAI missingKey = new MissingKeyAI();
            try (AIRecommendationService localAssistant = new AIRecommendationService(foods, categories, accounts,
                    sessions, missingKey, new com.foodmanagement.service.OrderPricingService(),
                    java.time.Clock.systemDefaultZone(), System::nanoTime,
                    java.util.concurrent.Executors.newSingleThreadExecutor(task -> {
                        Thread thread = new Thread(task, "foodmanagement-ai-local-integration");
                        thread.setDaemon(true);
                        return thread;
                    }))) {
                AIRecommendationResult local = localAssistant.recommend(new AIRecommendationRequest(
                        "Combo cho 2 người dưới 200k")).get(10, TimeUnit.SECONDS);
                assertEquals(AIRecommendationResult.Status.RECOMMENDATIONS, local.status());
                assertEquals(AIRecommendationResult.Source.LOCAL_FALLBACK, local.source());
                assertTrue(missingKey.inputs.isEmpty(), "Missing key must not call the provider.");
                assertTrue(local.recommendations().stream().allMatch(option ->
                        option.total().compareTo(new BigDecimal("200000.00")) <= 0));

                var orderService = new com.foodmanagement.service.OrderService(new OrderDao(), accounts, sessions);
                var tableService = new com.foodmanagement.service.RestaurantTableService(
                        new RestaurantTableDao(), accounts, sessions);
                var pos = new com.foodmanagement.service.RecommendationOrderService(orderService, foods,
                        tableService, new com.foodmanagement.service.OrderPricingService());
                var preview = pos.preview(local.recommendations().getFirst());
                assertTrue(preview.total().compareTo(new BigDecimal("200000.00")) <= 0);
                assertFalse(preview.lines().isEmpty());

                var tableChoice = pos.tableChoices().stream()
                        .filter(choice -> choice.openOrderId() == null && choice.table().active())
                        .findFirst().orElseThrow(() -> new AssertionError("No active table without an OPEN order."));
                var added = pos.add(java.util.UUID.randomUUID(), sessions.requireSession(),
                        tableChoice.table().id(), null, preview);
                fixtureOrderId[0] = added.order().id();
                assertEquals(com.foodmanagement.dao.RecommendationOrderAddResult.Status.ADDED, added.status());
                assertEquals(com.foodmanagement.model.OrderStatus.OPEN, added.order().status());

                try (Connection connection = DatabaseConnection.open();
                     PreparedStatement order = connection.prepareStatement(
                             "SELECT table_id,status FROM orders WHERE id=?");
                     PreparedStatement details = connection.prepareStatement(
                             "SELECT food_id,quantity,unit_price FROM order_details WHERE order_id=? ORDER BY food_id");
                     PreparedStatement invoice = connection.prepareStatement(
                             "SELECT COUNT(*) FROM invoices WHERE order_id=?")) {
                    order.setLong(1, fixtureOrderId[0]);
                    try (ResultSet row = order.executeQuery()) {
                        assertTrue(row.next(), "Confirmed add must persist the order transaction.");
                        assertEquals(tableChoice.table().id(), row.getLong("table_id"));
                        assertEquals("OPEN", row.getString("status"));
                    }
                    details.setLong(1, fixtureOrderId[0]);
                    try (ResultSet rows = details.executeQuery()) {
                        for (var line : preview.lines()) {
                            assertTrue(rows.next(), "Every preview line must be persisted.");
                            assertEquals(line.foodId(), rows.getLong("food_id"));
                            assertEquals(line.quantity(), rows.getInt("quantity"));
                            assertEquals(0, line.unitPrice().compareTo(rows.getBigDecimal("unit_price")));
                        }
                        assertFalse(rows.next(), "The transaction must not add unexpected combo lines.");
                    }
                    invoice.setLong(1, fixtureOrderId[0]);
                    try (ResultSet row = invoice.executeQuery()) {
                        assertTrue(row.next());
                        assertEquals(0, row.getInt(1), "Recommendation add must not create an invoice.");
                    }
                }
            }
        } finally {
            if (fixtureOrderId[0] > 0) {
                try (Connection connection = DatabaseConnection.open()) {
                    connection.setAutoCommit(false);
                    try (PreparedStatement details = connection.prepareStatement(
                            "DELETE FROM order_details WHERE order_id=?");
                         PreparedStatement order = connection.prepareStatement(
                                 "DELETE FROM orders WHERE id=? AND status='OPEN'")) {
                        details.setLong(1, fixtureOrderId[0]);
                        details.executeUpdate();
                        order.setLong(1, fixtureOrderId[0]);
                        assertEquals(1, order.executeUpdate(), "Cleanup must delete only this OPEN fixture order.");
                        connection.commit();
                    } catch (Exception cleanupFailure) {
                        connection.rollback();
                        throw cleanupFailure;
                    }
                }
            }
            if (tempIds[0] > 0) foodDao.delete(tempIds[0]);
            if (tempIds[1] > 0) promotionDao.deleteIfUnreferenced(tempIds[1]);
            new AuthenticationService(accounts, sessions, new PasswordHasher()).logout();
        }

        assertEquals(before, posSnapshot(), "assistant must not create or alter orders, details, or invoices");
        assertEquals(tablesBefore, new RestaurantTableDao().findAll(), "assistant must not change table state");
        assertTrue(foodDao.findById(tempIds[0]).isEmpty());
        assertTrue(promotionDao.findById(tempIds[1]).isEmpty());
    }

    private static long count(Connection connection, String table) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM `" + table + "`" );
             ResultSet result = statement.executeQuery()) {
            assertTrue(result.next()); return result.getLong(1);
        }
    }

    private static PosSnapshot posSnapshot() throws Exception {
        try (Connection connection = DatabaseConnection.open()) {
            return new PosSnapshot(count(connection, "orders"), count(connection, "order_details"), count(connection, "invoices"));
        }
    }

    private static AIClient.Response recommendation(long id, int quantity) {
        JsonObject root = new JsonObject(); root.addProperty("kind", "recommendations"); root.addProperty("message", "Combo");
        JsonObject option = new JsonObject(); option.addProperty("title", "Món kiểm thử"); option.addProperty("reason", "Khuyến mại hiện hành");
        JsonObject item = new JsonObject(); item.addProperty("foodId", id); item.addProperty("quantity", quantity);
        JsonArray items = new JsonArray(); items.add(item); option.add("items", items);
        JsonArray options = new JsonArray(); options.add(option); root.add("recommendations", options);
        return new AIClient.Response(root);
    }

    private record PosSnapshot(long orders, long details, long invoices) { }

    private static final class FakeAI implements AIClient {
        final Queue<CompletableFuture<Response>> queue = new ArrayDeque<>();
        final List<Request> inputs = new java.util.concurrent.CopyOnWriteArrayList<>();
        volatile long targetFoodId;
        volatile java.util.concurrent.CountDownLatch started = new java.util.concurrent.CountDownLatch(1);
        volatile CompletableFuture<Response> pending;
        @Override public CompletableFuture<Response> generate(Request request) {
            inputs.add(request);
            JsonObject payload = JsonParser.parseString(request.input()).getAsJsonObject();
            if (inputs.size() == 1 || inputs.size() == 2) {
                assertTrue(payload.getAsJsonArray("menu_candidates").asList().stream()
                        .anyMatch(item -> item.getAsJsonObject().get("foodId").getAsLong() == targetFoodId));
            }
            CompletableFuture<Response> next = queue.remove();
            pending = next;
            started.countDown();
            return next;
        }
    }

    private static final class MissingKeyAI implements AIClient {
        final List<Request> inputs = new java.util.concurrent.CopyOnWriteArrayList<>();
        @Override public CompletableFuture<Response> generate(Request request) {
            inputs.add(request);
            return CompletableFuture.failedFuture(new AssertionError("Missing key must not reach Gemini."));
        }
        @Override public java.util.Optional<com.foodmanagement.ai.AIClientException.Reason> configurationFailure() {
            return java.util.Optional.of(com.foodmanagement.ai.AIClientException.Reason.MISSING_API_KEY);
        }
    }
}
