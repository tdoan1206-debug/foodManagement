package com.foodmanagement.ui;

import com.foodmanagement.dao.OrderRepository;
import com.foodmanagement.dao.RestaurantTableRepository;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.service.OrderService;
import com.foodmanagement.service.RestaurantTableService;
import com.foodmanagement.support.DashboardFixture;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.chart.BarChart;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.*;

import java.lang.reflect.Proxy;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class DashboardUiTest {
    private DashboardFixture fixture;
    private Stage stage;
    private Parent shell;
    private AppNavigator navigator;

    @BeforeAll static void startToolkit() throws Exception {
        CountDownLatch ready = new CountDownLatch(1);
        Platform.startup(() -> { Platform.setImplicitExit(false); ready.countDown(); });
        assertTrue(ready.await(10, TimeUnit.SECONDS));
    }
    @AfterAll static void stopToolkit() { Platform.exit(); }
    @AfterEach void closeStage() throws Exception {
        if (stage != null) fx(() -> {
            for (Window window : List.copyOf(Window.getWindows())) if (window instanceof Stage s) s.hide();
            return null;
        });
    }

    @Test void adminSeesRealReportShapeAndAllQuickRoutesWork() throws Exception {
        open(RoleCode.ADMIN);
        awaitDashboard();
        fx(() -> {
            assertEquals("Tổng quan kinh doanh", label("titleLabel"));
            assertEquals(4, node("kpiGrid", GridPane.class).getChildren().size());
            var firstKpi = (javafx.scene.layout.VBox) node("kpiGrid", GridPane.class).getChildren().getFirst();
            assertEquals("1.000 ₫", ((Label) firstKpi.getChildren().getLast()).getText());
            var chart = (BarChart<?, ?>) node("chartSection", javafx.scene.layout.VBox.class).getChildren().get(1);
            assertEquals(7, chart.getData().getFirst().getData().size());
            assertEquals(1000.0, ((Number) chart.getData().getFirst().getData().getLast().getYValue()).doubleValue());
            assertTrue(visible("topSection"));
            assertEquals(1, node("recentTable", TableView.class).getItems().size());
            var firstRow = (javafx.scene.layout.HBox) node("topSection", javafx.scene.layout.VBox.class)
                    .getChildren().get(1);
            assertEquals("Bánh flan", ((Label) firstRow.getChildren().get(1)).getText());
            return null;
        });
        assertEquals(1, fixture.statisticsCalls.get());
        for (String route : List.of("SALES", "TABLES", "HISTORY", "STATISTICS")) {
            fx(() -> { node("dashboard" + route + "Action", Button.class).fire(); return null; });
            String title = switch (route) {
                case "SALES" -> "Bán hàng";
                case "TABLES" -> "Bàn phục vụ";
                case "HISTORY" -> "Lịch sử hóa đơn";
                default -> "Thống kê";
            };
            assertEquals(title, fx(() -> label("sectionTitle")));
            fx(() -> { node("homeNavButton", ToggleButton.class).fire(); return null; });
            awaitDashboard();
        }
    }

    @Test void staffHasOnlyOperationalDataAndCanOpenHistoryAndSales() throws Exception {
        open(RoleCode.STAFF);
        awaitDashboard();
        fx(() -> {
            assertEquals("Tổng quan phục vụ", label("titleLabel"));
            assertFalse(visible("chartSection"));
            assertFalse(visible("topSection"));
            assertNull(shell.lookup("#dashboardSTATISTICSAction"));
        assertNotNull(shell.lookup("#dashboardTABLESAction"));
            assertFalse(node("statisticsNavButton", ToggleButton.class).isVisible());
            assertEquals(4, node("kpiGrid", GridPane.class).getChildren().size());
            node("dashboardHISTORYAction", Button.class).fire();
            assertEquals("Lịch sử hóa đơn", label("sectionTitle"));
            node("homeNavButton", ToggleButton.class).fire();
            return null;
        });
        awaitDashboard();
        fx(() -> { node("dashboardSALESAction", Button.class).fire(); return null; });
        assertEquals("Bán hàng", fx(() -> label("sectionTitle")));
        assertEquals(0, fixture.statisticsCalls.get());
    }

    @Test void operationRowsAndDistributionFitCardAtDesktopAndSmallWidths() throws Exception {
        open(RoleCode.ADMIN);
        awaitDashboard();
        for (int width : new int[]{1000, 1366, 1920}) {
            fx(() -> { stage.setWidth(width); stage.setHeight(width == 1000 ? 600 : 768); return null; });
            await(() -> Math.abs(stage.getWidth() - width) < 2);
            fx(() -> {
                shell.applyCss(); shell.layout();
                var card = node("operationsSection", javafx.scene.layout.VBox.class);
                var content = node("operationsValues", javafx.scene.layout.VBox.class);
                var bounds = card.localToScene(card.getBoundsInLocal());
                assertTrue(content.getWidth() > 0);
                for (var child : content.getChildren()) {
                    var b = child.localToScene(child.getBoundsInLocal());
                    assertTrue(b.getMinX() >= bounds.getMinX() - 1 && b.getMaxX() <= bounds.getMaxX() + 1,
                            "Operation content outside card: " + child);
                    if (child instanceof javafx.scene.layout.Pane pane) {
                        for (var item : pane.getChildren()) {
                            var itemBounds = item.localToScene(item.getBoundsInLocal());
                            assertTrue(itemBounds.getMinX() >= bounds.getMinX() - 1
                                    && itemBounds.getMaxX() <= bounds.getMaxX() + 1,
                                    "Operation item outside card: " + item);
                        }
                    }
                }
                assertEquals(3, node("dashboardTableDistribution", javafx.scene.layout.HBox.class).getChildren().size());
                return null;
            });
        }
        fixture.empty = true;
        fx(() -> { node("refreshButton", Button.class).fire(); return null; });
        awaitDashboard();
        fx(() -> {
            assertEquals(1, node("dashboardTableDistribution", javafx.scene.layout.HBox.class).getChildren().size());
            return null;
        });
    }

    @Test void refreshEmptyFailureRecoveryAndSmallWindow() throws Exception {
        open(RoleCode.ADMIN);
        awaitDashboard();
        fixture.empty = true;
        fx(() -> { node("refreshButton", Button.class).fire(); return null; });
        awaitDashboard();
        fx(() -> {
            assertTrue(node("recentTable", TableView.class).getItems().isEmpty());
            assertTrue(visible("topSection"));
            stage.setWidth(1000); stage.setHeight(600);
            return null;
        });
        await(() -> node("kpiGrid", GridPane.class).getColumnConstraints().size() == 2);
        fixture.failure = new SQLException("private connection", "08001");
        fx(() -> { node("refreshButton", Button.class).fire(); return null; });
        await(() -> visible("stateBox") && label("stateLabel").contains("Không thể kết nối"));
        assertFalse(fx(() -> visible("dashboardScroll")));
        assertFalse(fx(() -> label("stateLabel").contains("private")));
        fixture.empty = false;
        fx(() -> { node("refreshButton", Button.class).fire(); return null; });
        awaitDashboard();
        fx(() -> {
            assertEquals(4, node("kpiGrid", GridPane.class).getChildren().size());
            assertEquals(2, node("kpiGrid", GridPane.class).getColumnConstraints().size());
            return null;
        });
        fixture.active = false;
        fx(() -> { node("refreshButton", Button.class).fire(); return null; });
        await(() -> visible("stateBox") && label("stateLabel").contains("đăng nhập lại"));
        assertFalse(fixture.sessions.isAuthenticated());
    }

    @Test void switchingAccountsDuringLoadCannotExposeAdminData() throws Exception {
        open(RoleCode.ADMIN);
        awaitDashboard();
        fixture.started = new CountDownLatch(1);
        var started = fixture.started;
        fixture.release = new CountDownLatch(1);
        fx(() -> { node("refreshButton", Button.class).fire(); return null; });
        Parent oldRoot = shell;
        try {
            assertTrue(started.await(5, TimeUnit.SECONDS));
            fx(() -> {
                fixture.sessions.end();
                fixture.start(RoleCode.STAFF);
                shell = navigator.load("/fxml/main.fxml");
                stage.setScene(new Scene(shell, 1360, 780));
                return null;
            });
        } finally { fixture.release.countDown(); }
        awaitDashboard();
        fx(() -> {
            assertEquals("Tổng quan phục vụ", label("titleLabel"));
            assertFalse(visible("chartSection"));
            assertFalse(visible("topSection"));
            assertFalse(node("statisticsNavButton", ToggleButton.class).isVisible());
            assertFalse(oldRoot.lookup("#dashboardScroll").isVisible());
            return null;
        });
        assertEquals(1, fixture.statisticsCalls.get());
    }

    @Test void leavingDashboardIgnoresItsPendingResult() throws Exception {
        open(RoleCode.ADMIN);
        awaitDashboard();
        fixture.started = new CountDownLatch(1);
        var started = fixture.started;
        fixture.release = new CountDownLatch(1);
        var oldScroll = fx(() -> node("dashboardScroll", ScrollPane.class));
        fx(() -> { node("refreshButton", Button.class).fire(); return null; });
        try {
            assertTrue(started.await(5, TimeUnit.SECONDS));
            fx(() -> { node("historyNavButton", ToggleButton.class).fire(); return null; });
        } finally { fixture.release.countDown(); }
        await(() -> visible("invoiceTable"));
        assertFalse(fx(oldScroll::isVisible));
        fx(() -> { node("homeNavButton", ToggleButton.class).fire(); return null; });
        awaitDashboard();
    }

    private void open(RoleCode role) throws Exception {
        fixture = new DashboardFixture();
        fixture.start(role);
        RestaurantTableRepository tables = (RestaurantTableRepository) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{RestaurantTableRepository.class}, (p, m, a) -> {
                    if (m.getName().equals("findAll") || m.getName().equals("findStatusInconsistencies")) return List.of();
                    throw new UnsupportedOperationException(m.getName());
                });
        OrderRepository orders = (OrderRepository) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{OrderRepository.class}, (p, m, a) -> { throw new UnsupportedOperationException(); });
        var tableService = new RestaurantTableService(tables, fixture.accounts, fixture.sessions);
        var orderService = new OrderService(orders, fixture.accounts, fixture.sessions);
        fx(() -> {
            stage = new Stage();
            navigator = new AppNavigator(stage);
            navigator.setControllerFactory(new AppControllerFactory(null, null, null, null, null, tableService,
                    orderService, null, fixture.history, fixture.statistics, fixture.dashboard, fixture.sessions, navigator));
            shell = navigator.load("/fxml/main.fxml");
            stage.setScene(new Scene(shell, 1360, 780));
            stage.show();
            return null;
        });
    }

    private <T> T node(String id, Class<T> type) { return type.cast(shell.lookup("#" + id)); }
    private String label(String id) { return node(id, Label.class).getText(); }
    private boolean visible(String id) { var n = shell.lookup("#" + id); return n != null && n.isVisible(); }
    private void awaitDashboard() throws Exception { await(() -> visible("dashboardScroll")); }
    private static void await(Callable<Boolean> condition) throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (System.nanoTime() < end) {
            if (fx(condition)) return;
            Thread.sleep(30);
        }
        fail("JavaFX condition did not become true");
    }
    private static <T> T fx(Callable<T> action) throws Exception {
        if (Platform.isFxApplicationThread()) return action.call();
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Platform.runLater(() -> {
            try { result.set(action.call()); } catch (Throwable e) { failure.set(e); }
            finally { done.countDown(); }
        });
        assertTrue(done.await(10, TimeUnit.SECONDS));
        if (failure.get() instanceof Exception e) throw e;
        if (failure.get() != null) throw new AssertionError(failure.get());
        return result.get();
    }
}
