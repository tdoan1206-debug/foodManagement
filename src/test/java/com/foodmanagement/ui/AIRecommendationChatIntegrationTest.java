package com.foodmanagement.ui;

import com.foodmanagement.ai.AIClient;
import com.foodmanagement.ai.AIRecommendationRequest;
import com.foodmanagement.ai.AIRecommendationGateway;
import com.foodmanagement.ai.AIRecommendationService;
import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.dao.AccountRepository;
import com.foodmanagement.dao.CategoryDao;
import com.foodmanagement.dao.FoodDao;
import com.foodmanagement.dao.PromotionDao;
import com.foodmanagement.dao.UserAccountDao;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import com.foodmanagement.service.CategoryService;
import com.foodmanagement.service.FoodService;
import com.foodmanagement.ui.controller.AIChatController;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class AIRecommendationChatIntegrationTest {
    @BeforeAll static void startToolkit() throws Exception {
        var ready = new java.util.concurrent.CountDownLatch(1);
        Platform.startup(() -> { Platform.setImplicitExit(false); ready.countDown(); });
        assertTrue(ready.await(10, TimeUnit.SECONDS));
    }

    @AfterAll static void stopToolkit() { Platform.exit(); }

    @Test void controllerRecommendationServiceReadsTestMenuAndDoesNotMutatePos() throws Exception {
        Assumptions.assumeTrue(Boolean.getBoolean("foodmanagement.integrationTest")
                && com.foodmanagement.config.TestDatabaseSettings.isConfigured());
        try (Connection connection = DatabaseConnection.open(); Statement statement = connection.createStatement();
             ResultSet identity = statement.executeQuery("SELECT DATABASE(), CURRENT_USER()")) {
            assertTrue(identity.next());
            assertEquals("food_management_test", identity.getString(1));
            assertTrue(identity.getString(2).startsWith("food_test@"));
        }

        Map<String, List<List<String>>> posBefore = posSnapshot();
        AccountRepository accounts = new UserAccountDao();
        var admin = accounts.findByUsername("admin").orElseThrow();
        assertTrue(admin.user().active());
        assertEquals("ADMIN", admin.role().code());
        SessionManager sessions = new SessionManager();
        UserSession session = new UserSession(admin.user().id(), admin.user().username(),
                admin.user().fullName(), RoleCode.ADMIN);
        sessions.start(session);
        CategoryDao categoryDao = new CategoryDao();
        PromotionDao promotionDao = new PromotionDao();
        FoodDao foodDao = new FoodDao();
        CategoryService categories = new CategoryService(categoryDao, accounts, sessions);
        FoodService foods = new FoodService(foodDao, categoryDao, promotionDao, accounts, sessions);
        MenuSelectingFakeAI fake = new MenuSelectingFakeAI();
        AIRecommendationService service = new AIRecommendationService(foods, categories, accounts, sessions, fake);
        AtomicReference<CompletableFuture<com.foodmanagement.ai.AIRecommendationResult>> backendFuture = new AtomicReference<>();
        AIRecommendationGateway gateway = new AIRecommendationGateway() {
            @Override public CompletableFuture<com.foodmanagement.ai.AIRecommendationResult> recommend(AIRecommendationRequest request) {
                CompletableFuture<com.foodmanagement.ai.AIRecommendationResult> result = service.recommend(request);
                backendFuture.set(result);
                return result;
            }
            @Override public boolean isBusy() { return service.isBusy(); }
            @Override public void clearConversation() { service.clearConversation(); }
            @Override public boolean cancelCurrentRequest() { return service.cancelCurrentRequest(); }
        };
        AIChatConversationState conversation = new AIChatConversationState(sessions);
        AtomicReference<AIChatController> controller = new AtomicReference<>();
        AtomicReference<Stage> stage = new AtomicReference<>();
        try {
            Parent root = fx(() -> {
                FXMLLoader loader = new FXMLLoader(AIRecommendationChatIntegrationTest.class.getResource("/fxml/ai-chat.fxml"));
                loader.setControllerFactory(type -> {
                    if (type == AIChatController.class) {
                        AIChatController created = new AIChatController(gateway, sessions, conversation);
                        controller.set(created);
                        return created;
                    }
                    throw new IllegalArgumentException(type.getName());
                });
                Parent loaded = loader.load();
                loaded.getStylesheets().add(AIRecommendationChatIntegrationTest.class
                        .getResource("/css/app.css").toExternalForm());
                Stage shown = new Stage();
                shown.setScene(new Scene(loaded, 1120, 720));
                shown.show();
                stage.set(shown);
                loaded.applyCss();
                loaded.layout();
                return loaded;
            });
            fx(() -> {
                ((TextArea) root.lookup("#messageInput")).setText("Gợi ý món dưới 100.000 đồng");
                ((Button) root.lookup("#sendButton")).fire();
                return null;
            });
            var backendResult = backendFuture.get().get(10, TimeUnit.SECONDS);
            assertEquals(com.foodmanagement.ai.AIRecommendationResult.Status.RECOMMENDATIONS, backendResult.status(),
                    "The service should validate the menu result before it reaches the controller; fake calls="
                            + fake.callCount + ", selected=" + fake.selectedName + ", failure="
                            + backendResult.failure() + ", message=" + backendResult.message());
            awaitFx(() -> root.lookup(".ai-recommendation-option") != null
                    || !((Label) root.lookup("#requestStatus")).getText().isBlank());
            assertNotNull(root.lookup(".ai-recommendation-option"),
                    "The backend did not return a recommendation: " + fx(() -> ((Label) root.lookup("#requestStatus")).getText()));
            assertEquals(1, fake.callCount);
            assertNotNull(fake.selectedName);
            assertTrue(fx(() -> root.lookupAll(".ai-recommendation-food-name").stream()
                    .filter(Label.class::isInstance).map(Label.class::cast).map(Label::getText)
                    .anyMatch(fake.selectedName::equals)),
                    "The displayed food must come from the database menu sent to the fake AI client");
            assertTrue(fx(() -> {
                var totalRow = (javafx.scene.layout.HBox) root.lookup(".ai-recommendation-total-strong");
                return totalRow.getChildren().stream().filter(Label.class::isInstance).map(Label.class::cast)
                        .map(Label::getText).anyMatch(value -> value.matches("[0-9.]+ ₫"));
            }));
            assertNotNull(fx(() -> root.lookup(".ai-chat-price-note")));
            assertTrue(posBefore.equals(posSnapshot()),
                    "Recommendations are read-only and must not create orders or change tables");
        } finally {
            fx(() -> {
                if (controller.get() != null) controller.get().disposeView();
                if (stage.get() != null) stage.get().close();
                return null;
            });
            service.close();
            conversation.close();
        }
    }

    private static Map<String, List<List<String>>> posSnapshot() throws Exception {
        Map<String, List<List<String>>> result = new LinkedHashMap<>();
        for (String table : List.of("orders", "order_details", "invoices", "restaurant_tables")) {
            List<List<String>> rows = new ArrayList<>();
            try (Connection connection = DatabaseConnection.open(); Statement statement = connection.createStatement();
                 ResultSet values = statement.executeQuery("SELECT * FROM " + table + " ORDER BY id")) {
                int columns = values.getMetaData().getColumnCount();
                while (values.next()) {
                    List<String> row = new ArrayList<>(columns);
                    for (int column = 1; column <= columns; column++) row.add(values.getString(column));
                    rows.add(java.util.Collections.unmodifiableList(row));
                }
            }
            result.put(table, List.copyOf(rows));
        }
        return Map.copyOf(result);
    }

    private static void awaitFx(java.util.function.BooleanSupplier condition) throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (System.nanoTime() < end) {
            if (fx(condition::getAsBoolean)) return;
            Thread.yield();
        }
        fail("Timed out waiting for database-backed recommendation render");
    }

    private static <T> T fx(java.util.concurrent.Callable<T> task) throws Exception {
        if (Platform.isFxApplicationThread()) return task.call();
        var ready = new java.util.concurrent.CountDownLatch(1);
        AtomicReference<T> value = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Platform.runLater(() -> {
            try { value.set(task.call()); }
            catch (Throwable error) { failure.set(error); }
            finally { ready.countDown(); }
        });
        assertTrue(ready.await(10, TimeUnit.SECONDS));
        if (failure.get() != null) throw new AssertionError(failure.get());
        return value.get();
    }

    private static final class MenuSelectingFakeAI implements AIClient {
        private volatile int callCount;
        private volatile String selectedName;

        @Override
        public CompletableFuture<Response> generate(Request request) {
            callCount++;
            JsonObject envelope = JsonParser.parseString(request.input()).getAsJsonObject();
            JsonArray candidates = envelope.getAsJsonArray("menu_candidates");
            JsonObject selected = null;
            for (var candidate : candidates) {
                JsonObject item = candidate.getAsJsonObject();
                if (new BigDecimal(item.get("estimatedUnitPrice").getAsString())
                        .compareTo(new BigDecimal("100000")) <= 0) {
                    selected = item;
                    if (item.has("promotionName") && !item.get("promotionName").isJsonNull()) break;
                }
            }
            if (selected == null) return CompletableFuture.failedFuture(new IllegalStateException("No affordable test menu item"));
            selectedName = selected.get("name").getAsString();
            JsonObject food = new JsonObject();
            food.addProperty("foodId", selected.get("foodId").getAsLong());
            food.addProperty("quantity", 1);
            JsonObject option = new JsonObject();
            option.addProperty("title", "Gợi ý từ thực đơn hiện tại");
            option.addProperty("reason", "Phù hợp với yêu cầu của bạn");
            JsonArray items = new JsonArray();
            items.add(food);
            option.add("items", items);
            JsonArray options = new JsonArray();
            options.add(option);
            JsonObject output = new JsonObject();
            output.addProperty("kind", "recommendations");
            output.addProperty("message", "Đây là một lựa chọn từ thực đơn hiện tại.");
            output.add("recommendations", options);
            return CompletableFuture.completedFuture(new Response(output));
        }
    }
}
