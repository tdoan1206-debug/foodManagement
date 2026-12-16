package com.foodmanagement.ui;

import com.foodmanagement.ai.AIRecommendationGateway;
import com.foodmanagement.ai.AIRecommendationOption;
import com.foodmanagement.ai.AIRecommendationRequest;
import com.foodmanagement.ai.AIRecommendationResult;
import com.foodmanagement.ai.AIRecommendedItem;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import com.foodmanagement.ui.controller.AIChatController;
import com.foodmanagement.service.OrderPricingService;
import com.foodmanagement.service.RecommendationOrderService;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.scene.image.WritableImage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicInteger;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class AIChatUiTest {
    @BeforeAll static void startToolkit() throws Exception {
        var ready = new java.util.concurrent.CountDownLatch(1);
        Platform.startup(() -> { Platform.setImplicitExit(false); ready.countDown(); });
        assertTrue(ready.await(10, TimeUnit.SECONDS));
    }

    @AfterAll static void stopToolkit() {
        Platform.runLater(() -> Window.getWindows().forEach(Window::hide));
        Platform.exit();
    }

    @Test void suggestionOnlyFillsInputAndUnicodeCounterUsesCodePoints() throws Exception {
        Fixture fixture = open(RoleCode.ADMIN);
        try {
            String suggestionText = fx(() -> {
                Button suggestion = fixture.root.lookupAll(".ai-chat-suggestion").stream()
                        .filter(Button.class::isInstance).map(Button.class::cast).findFirst().orElseThrow();
                suggestion.fire();
                return suggestion.getText();
            });
            assertEquals(suggestionText, fx(() -> input(fixture).getText()));
            assertEquals(0, fixture.gateway.requestCount());

            fx(() -> {
                input(fixture).setText("😀".repeat(500));
                return null;
            });
            assertEquals("500 / 500", fx(() -> label(fixture, "characterCount").getText()));
            assertFalse(fx(() -> button(fixture, "sendButton").isDisabled()));
            fx(() -> { input(fixture).appendText("😀"); return null; });
            assertEquals("501 / 500", fx(() -> label(fixture, "characterCount").getText()));
            assertTrue(fx(() -> button(fixture, "sendButton").isDisabled()));
        } finally { fixture.close(); }
    }

    @Test void enterSendsOnceShiftEnterDoesNotAndValidatedRecommendationRendersMoney() throws Exception {
        Fixture fixture = open(RoleCode.STAFF);
        try {
            fx(() -> {
                input(fixture).setText("Gợi ý Phở cho hai người");
                KeyEvent shiftEnter = new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER,
                        true, false, false, false);
                input(fixture).fireEvent(shiftEnter);
                assertFalse(shiftEnter.isConsumed());
                assertEquals(0, fixture.gateway.requestCount());
                input(fixture).fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER,
                        false, false, false, false));
                return null;
            });
            assertEquals(1, fixture.gateway.requestCount());
            assertTrue(fx(() -> button(fixture, "stopButton").isVisible()));
            assertFalse(fx(() -> button(fixture, "sendButton").isVisible()));

            fixture.gateway.complete(recommendation());
            awaitFx(() -> fixture.root.lookup(".ai-recommendation-option") != null);
            assertEquals(List.of("Tổng dự kiến", "90.000 ₫"), fx(() -> {
                var row = (javafx.scene.layout.HBox) fixture.root.lookup(".ai-recommendation-total-strong");
                return row.getChildren().stream().filter(Label.class::isInstance).map(Label.class::cast)
                        .map(Label::getText).toList();
            }));
            fx(() -> { saveSnapshot(fixture.root); return null; });
            assertEquals(1, fixture.gateway.requestCount(), "Repeated Enter events must not start a duplicate request");
            assertEquals("", fx(() -> input(fixture).getText()));
        } finally { fixture.close(); }
    }

    @Test void addToOrderButtonAppearsOnlyForValidatedRecommendationCards() throws Exception {
        Fixture fixture = open(RoleCode.ADMIN, true);
        try {
            fx(() -> { input(fixture).setText("Gợi ý món"); button(fixture, "sendButton").fire(); return null; });
            fixture.gateway.complete(recommendation());
            awaitFx(() -> fixture.root.lookup(".ai-add-recommendation-button") != null);
            assertEquals("Thêm vào đơn", fx(() -> ((Button) fixture.root.lookup(".ai-add-recommendation-button")).getText()));
            fx(() -> { button(fixture, "newConversationButton").fire(); return null; });
            fx(() -> { input(fixture).setText("Chào"); button(fixture, "sendButton").fire(); return null; });
            fixture.gateway.complete(new AIRecommendationResult(AIRecommendationResult.Status.ANSWER,
                    AIRecommendationResult.Source.GEMINI, "Xin chào", List.of(), List.of(), null));
            awaitFx(() -> fixture.root.lookup(".ai-chat-response-text") != null
                    && ((Label) fixture.root.lookup(".ai-chat-response-text")).getText().equals("Xin chào"));
            assertNull(fx(() -> fixture.root.lookup(".ai-add-recommendation-button")));
        } finally { fixture.close(); }
    }

    @Test void localFallbackUsesTheSameCardAndShowsItsSource() throws Exception {
        Fixture fixture = open(RoleCode.ADMIN, true);
        try {
            fx(() -> { input(fixture).setText("Gợi ý món"); button(fixture, "sendButton").fire(); return null; });
            fixture.gateway.complete(recommendation(AIRecommendationResult.Source.LOCAL_FALLBACK,
                    "Đang sử dụng chế độ gợi ý từ thực đơn."));
            awaitFx(() -> fixture.root.lookup(".ai-add-recommendation-button") != null);
            assertEquals("Nguồn: Thực đơn hiện tại", fx(() -> ((Label) fixture.root.lookup(".ai-recommendation-source")).getText()));
            assertEquals("Thêm vào đơn", fx(() -> ((Button) fixture.root.lookup(".ai-add-recommendation-button")).getText()));
            assertTrue(fx(() -> ((Label) fixture.root.lookup(".ai-chat-response-text")).getText()
                    .contains("Đang sử dụng chế độ gợi ý từ thực đơn")));
        } finally { fixture.close(); }
    }

    @Test void cancelAndNewConversationClearBackendAndOldCallbackCannotRepaintDisposedView() throws Exception {
        Fixture fixture = open(RoleCode.ADMIN);
        try {
            fx(() -> {
                input(fixture).setText("Gợi ý món");
                button(fixture, "sendButton").fire();
                return null;
            });
            assertTrue(fx(() -> button(fixture, "stopButton").isVisible()));
            fx(() -> { button(fixture, "stopButton").fire(); return null; });
            assertEquals(1, fixture.gateway.cancelCount);
            assertFalse(fx(() -> button(fixture, "stopButton").isVisible()));
            assertEquals("Đã dừng yêu cầu", fx(() -> label(fixture, "requestStatus").getText()));

            fx(() -> { button(fixture, "newConversationButton").fire(); return null; });
            assertEquals(1, fixture.gateway.clearCount);
            assertTrue(fx(() -> fixture.root.lookup("#welcomeState").isVisible()));
            assertTrue(fx(() -> input(fixture).getText().isEmpty()));
        } finally { fixture.close(); }
    }

    @Test void callbackArrivingAfterNavigationCannotUpdateDisposedController() throws Exception {
        Fixture fixture = open(RoleCode.ADMIN);
        try {
            fixture.gateway.ignoreCancellation = true;
            fx(() -> {
                input(fixture).setText("Gợi ý món");
                button(fixture, "sendButton").fire();
                return null;
            });
            fx(() -> { fixture.controller.disposeView(); return null; });
            assertTrue(fixture.gateway.complete(recommendation()));
            assertNull(fx(() -> fixture.root.lookup(".ai-chat-assistant-message")));
        } finally { fixture.close(); }
    }

    @Test void missingKeyIsShownAsSafeVietnameseWithoutTechnicalDetails() throws Exception {
        Fixture fixture = open(RoleCode.STAFF);
        try {
            fx(() -> {
                input(fixture).setText("Gợi ý món ăn");
                button(fixture, "sendButton").fire();
                return null;
            });
            fixture.gateway.complete(new AIRecommendationResult(AIRecommendationResult.Status.SERVICE_ERROR,
                    AIRecommendationResult.Source.GEMINI, "raw transport diagnostic", List.of(), List.of(),
                    AIRecommendationResult.Failure.MISSING_API_KEY));
            awaitFx(() -> label(fixture, "requestStatus").getText().contains("chưa được cấu hình"));
            String status = fx(() -> label(fixture, "requestStatus").getText());
            assertFalse(status.contains("raw transport"));
            assertEquals("Gợi ý món ăn", fx(() -> input(fixture).getText()));
        } finally { fixture.close(); }
    }

    @Test void invalidatedSessionRoutesThroughExpirationCallback() throws Exception {
        Fixture fixture = open(RoleCode.ADMIN);
        try {
            AtomicInteger expired = new AtomicInteger();
            fx(() -> {
                fixture.controller.setSessionExpiredAction(expired::incrementAndGet);
                input(fixture).setText("Gợi ý món");
                button(fixture, "sendButton").fire();
                return null;
            });
            fixture.sessions.end();
            fixture.gateway.complete(recommendation());
            awaitFx(() -> expired.get() == 1);
        } finally { fixture.close(); }
    }

    @Test void completedTurnsRestoreWithinSessionAndAreClearedOnAccountSwitch() throws Exception {
        SessionManager sessions = new SessionManager();
        UserSession admin = new UserSession(1, "admin", "Quản trị", RoleCode.ADMIN);
        sessions.start(admin);
        AIChatConversationState state = new AIChatConversationState(sessions);
        state.append(admin, "Món dưới 50.000", recommendation());
        Fixture restored = open(sessions, state, new FakeGateway());
        try {
            assertNotNull(fx(() -> restored.root.lookup(".ai-recommendation-option")));
            sessions.end();
            sessions.start(new UserSession(2, "staff", "Nhân viên", RoleCode.STAFF));
            assertTrue(state.turnsForCurrentSession().isEmpty());
            Fixture switched = open(sessions, state, new FakeGateway());
            try {
                assertNull(fx(() -> switched.root.lookup(".ai-recommendation-option")));
                assertTrue(fx(() -> switched.root.lookup("#welcomeState").isVisible()));
            } finally { switched.close(); }
        } finally {
            restored.close();
            state.close();
        }
    }

    private static AIRecommendationResult recommendation() {
        return recommendation(AIRecommendationResult.Source.GEMINI, "Đây là gợi ý phù hợp.");
    }

    private static AIRecommendationResult recommendation(AIRecommendationResult.Source source, String message) {
        AIRecommendedItem item = new AIRecommendedItem(7, "Phở bò", "Món chính", 2,
                new BigDecimal("50000.00"), new BigDecimal("5000.00"), new BigDecimal("45000.00"),
                new BigDecimal("100000.00"), new BigDecimal("10000.00"), new BigDecimal("90000.00"),
                "Ưu đãi cuối tuần", new BigDecimal("10.00"));
        AIRecommendationOption option = new AIRecommendationOption("Bữa trưa cho hai người", "Món đang có ưu đãi",
                List.of(item), new BigDecimal("100000.00"), new BigDecimal("10000.00"), new BigDecimal("90000.00"));
        return new AIRecommendationResult(AIRecommendationResult.Status.RECOMMENDATIONS,
                source, message, List.of(option), List.of(), null);
    }

    private static Fixture open(RoleCode role) throws Exception {
        SessionManager sessions = new SessionManager();
        sessions.start(new UserSession(role == RoleCode.ADMIN ? 1 : 2, role.name().toLowerCase(), role.name(), role));
        return open(sessions, new AIChatConversationState(sessions), new FakeGateway());
    }

    private static Fixture open(RoleCode role, boolean recommendationActions) throws Exception {
        SessionManager sessions = new SessionManager();
        sessions.start(new UserSession(role == RoleCode.ADMIN ? 1 : 2, role.name().toLowerCase(), role.name(), role));
        AtomicReference<AIChatController> controller = new AtomicReference<>();
        FakeGateway gateway = new FakeGateway();
        AIChatConversationState state = new AIChatConversationState(sessions);
        var recommendationOrders = recommendationActions
                ? new RecommendationOrderService(null, null, null, new OrderPricingService()) : null;
        Parent root = fx(() -> {
            FXMLLoader loader = new FXMLLoader(AIChatUiTest.class.getResource("/fxml/ai-chat.fxml"));
            loader.setControllerFactory(type -> {
                if (type == AIChatController.class) {
                    AIChatController result = new AIChatController(gateway, sessions, state, recommendationOrders);
                    controller.set(result); return result;
                }
                throw new IllegalArgumentException(type.getName());
            });
            Parent loaded = loader.load();
            loaded.getStylesheets().add(AIChatUiTest.class.getResource("/css/app.css").toExternalForm());
            Stage stage = new Stage(); stage.setScene(new Scene(loaded, 1120, 720)); stage.show();
            loaded.applyCss(); loaded.layout(); return loaded;
        });
        return new Fixture(root, controller.get(), gateway, state, sessions);
    }

    private static Fixture open(SessionManager sessions, AIChatConversationState state, FakeGateway gateway) throws Exception {
        AtomicReference<AIChatController> controller = new AtomicReference<>();
        Parent root = fx(() -> {
            FXMLLoader loader = new FXMLLoader(AIChatUiTest.class.getResource("/fxml/ai-chat.fxml"));
            loader.setControllerFactory(type -> {
                if (type == AIChatController.class) {
                    AIChatController result = new AIChatController(gateway, sessions, state);
                    controller.set(result);
                    return result;
                }
                throw new IllegalArgumentException(type.getName());
            });
            Parent loaded = loader.load();
            loaded.getStylesheets().add(AIChatUiTest.class.getResource("/css/app.css").toExternalForm());
            Stage stage = new Stage();
            stage.setScene(new Scene(loaded, 1120, 720));
            stage.show();
            loaded.applyCss();
            loaded.layout();
            return loaded;
        });
        return new Fixture(root, controller.get(), gateway, state, sessions);
    }

    private static TextArea input(Fixture fixture) { return (TextArea) fixture.root.lookup("#messageInput"); }
    private static Button button(Fixture fixture, String id) { return (Button) fixture.root.lookup("#" + id); }
    private static Label label(Fixture fixture, String id) { return (Label) fixture.root.lookup("#" + id); }

    private static void awaitFx(java.util.function.BooleanSupplier condition) throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < end) {
            if (fx(condition::getAsBoolean)) return;
            Thread.yield();
        }
        fail("Timed out waiting for JavaFX state");
    }

    private static void saveSnapshot(Parent root) throws IOException {
        WritableImage snapshot = root.snapshot(new SnapshotParameters(), null);
        int width = (int) Math.ceil(snapshot.getWidth());
        int height = (int) Math.ceil(snapshot.getHeight());
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        var pixels = snapshot.getPixelReader();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) image.setRGB(x, y, pixels.getArgb(x, y));
        }
        Path folder = Path.of("target", "ui-review");
        Files.createDirectories(folder);
        ImageIO.write(image, "png", folder.resolve("ai-chat.png").toFile());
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
        assertTrue(ready.await(5, TimeUnit.SECONDS));
        if (failure.get() != null) throw new AssertionError(failure.get());
        return value.get();
    }

    private static final class FakeGateway implements AIRecommendationGateway {
        private final List<String> messages = new CopyOnWriteArrayList<>();
        private CompletableFuture<AIRecommendationResult> pending;
        private volatile boolean busy;
        private boolean ignoreCancellation;
        private int cancelCount;
        private int clearCount;
        int requestCount() { return messages.size(); }
        boolean complete(AIRecommendationResult result) { busy = false; return pending.complete(result); }
        @Override public synchronized CompletableFuture<AIRecommendationResult> recommend(AIRecommendationRequest request) {
            requestCount();
            messages.add(request.message());
            pending = ignoreCancellation ? new NonCancellingFuture<>() : new CompletableFuture<>();
            busy = true;
            return pending;
        }
        @Override public boolean isBusy() { return busy; }
        @Override public synchronized void clearConversation() { clearCount++; busy = false; }
        @Override public synchronized boolean cancelCurrentRequest() { cancelCount++; busy = false; return true; }
    }

    private static final class NonCancellingFuture<T> extends CompletableFuture<T> {
        @Override public boolean cancel(boolean mayInterruptIfRunning) { return false; }
    }

    private record Fixture(Parent root, AIChatController controller, FakeGateway gateway,
                           AIChatConversationState state, SessionManager sessions) {
        void close() throws Exception {
            fx(() -> {
                controller.disposeView();
                List.copyOf(Window.getWindows()).forEach(Window::hide);
                return null;
            });
            state.close();
        }
    }
}
