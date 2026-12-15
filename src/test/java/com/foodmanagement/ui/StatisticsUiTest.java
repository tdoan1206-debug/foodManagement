package com.foodmanagement.ui;

import com.foodmanagement.dao.AccountRepository;
import com.foodmanagement.dao.StatisticsRepository;
import com.foodmanagement.model.*;
import com.foodmanagement.security.*;
import com.foodmanagement.service.StatisticsService;
import com.foodmanagement.ui.controller.StatisticsController;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.PieChart;
import javafx.scene.control.*;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.*;

import java.math.BigDecimal;
import java.lang.reflect.Proxy;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class StatisticsUiTest {
    private Parent shell;
    private Stage stage;
    private SessionManager sessions;
    private AppControllerFactory factory;
    private MemoryStatistics data;
    private volatile boolean accountActive = true;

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

    @Test void adminFiltersAndChartsUseOneReport() throws Exception {
        open(RoleCode.ADMIN);
        awaitReport();
        LocalDate today = LocalDate.now(StatisticsService.BUSINESS_ZONE);
        fx(() -> {
            assertTrue(toggle("statisticsNavButton").isVisible());
            assertTrue(toggle("monthButton").isSelected());
            assertEquals(today.withDayOfMonth(1), date("startDate").getValue());
            assertEquals(today.withDayOfMonth(today.lengthOfMonth()), date("endDate").getValue());
            assertEquals(StatisticsGranularity.DAY, grouping().getValue());
            assertEquals("1.000 ₫", label("revenueValue"));
            assertEquals("2", label("countValue"));
            assertEquals("100 ₫", label("discountValue"));
            assertEquals("500 ₫", label("averageValue"));
            assertEquals("1.100 ₫", label("subtotalValue"));
            assertEquals("3", label("quantityValue"));
            assertEquals(today.lengthOfMonth(), line().getData().getFirst().getData().size());
            assertEquals(2, pie().getData().size());
            assertEquals("60%", label("cashShare"));
            assertEquals("40%", label("transferShare"));
            assertEquals(2, table().getItems().size());
            assertEquals("Món lịch sử", table().getItems().getFirst().snapshotName());
            shell.applyCss(); shell.layout();
            assertFalse(shell.getStylesheets().isEmpty());
            assertNotNull(line().getData().getFirst().getData().getFirst().getNode());
            return null;
        });
        fx(() -> { toggle("todayButton").fire(); return null; });
        await(() -> visible("reportScroll") && data.lastPeriod.start().equals(today)
                && data.lastPeriod.end().equals(today));
        fx(() -> { toggle("monthButton").fire(); return null; });
        await(() -> visible("reportScroll") && data.lastPeriod.start().equals(today.withDayOfMonth(1)));
        fx(() -> {
            toggle("customButton").fire();
            date("startDate").setValue(LocalDate.of(2026, 11, 15));
            date("endDate").setValue(LocalDate.of(2026, 12, 15));
            grouping().setValue(StatisticsGranularity.MONTH);
            button("applyButton").fire();
            return null;
        });
        awaitReport();
        fx(() -> {
            assertTrue(toggle("customButton").isSelected());
            assertEquals(2, line().getData().getFirst().getData().size());
            assertTrue(label("periodLabel").contains("15/11/2026"));
            return null;
        });
        int calls = data.calls;
        fx(() -> { date("endDate").setValue(LocalDate.of(2026, 11, 14)); button("applyButton").fire(); return null; });
        assertTrue(fx(() -> label("stateLabel").contains("366")));
        assertEquals(calls, data.calls);
        fx(() -> { date("endDate").setValue(LocalDate.of(2028, 1, 1)); button("applyButton").fire(); return null; });
        assertTrue(fx(() -> label("stateLabel").contains("366")));
        assertEquals(calls, data.calls);
        assertFalse(fx(() -> visible("reportScroll")));
    }

    @Test void zeroRevenueWithPaidInvoiceAndResponsiveLayout() throws Exception {
        open(RoleCode.ADMIN);
        awaitReport();
        data.zeroRevenue = true;
        fx(() -> { button("refreshButton").fire(); return null; });
        await(() -> visible("reportScroll") && label("countValue").equals("1"));
        fx(() -> {
            assertFalse(visible("emptyLabel"));
            assertTrue(visible("paymentEmpty"));
            assertTrue(pie().getData().isEmpty());
            assertEquals("0%", label("cashShare"));
            assertEquals("0%", label("transferShare"));
            stage.setWidth(1000);
            stage.setHeight(600);
            return null;
        });
        await(() -> ((javafx.scene.layout.GridPane) shell.lookup("#kpiGrid")).getColumnConstraints().size() == 2);
        await(() -> {
            shell.applyCss(); shell.layout();
            var card = shell.lookup("#averageKpi");
            var chart = shell.lookup("#revenueChart");
            return card.localToScene(card.getBoundsInLocal()).getMaxY()
                    <= chart.localToScene(chart.getBoundsInLocal()).getMinY();
        });
        data.zeroRevenue = false;
        fx(() -> { button("refreshButton").fire(); return null; });
        await(() -> visible("reportScroll") && pie().getData().size() == 2);
        await(() -> pie().getData().getFirst().getNode() != null
                && pie().getData().getFirst().getNode().getStyleClass().contains("payment-cash")
                && pie().getData().getLast().getNode().getStyleClass().contains("payment-transfer"));
    }

    @Test void emptyErrorRefreshAndRevokedAccountClearOldResults() throws Exception {
        open(RoleCode.ADMIN);
        awaitReport();
        data.empty = true;
        fx(() -> { button("refreshButton").fire(); return null; });
        await(() -> visible("reportScroll") && label("countValue").equals("0"));
        fx(() -> {
            assertTrue(visible("emptyLabel"));
            assertTrue(visible("paymentEmpty"));
            assertFalse(pie().isVisible());
            assertTrue(pie().getData().isEmpty());
            assertEquals("0%", label("cashShare"));
            assertEquals("0%", label("transferShare"));
            assertTrue(table().getItems().isEmpty());
            return null;
        });
        data.failure = new SQLException("private connection", "08001");
        fx(() -> { button("refreshButton").fire(); return null; });
        await(() -> visible("stateBox") && label("stateLabel").contains("Không thể kết nối"));
        assertFalse(fx(() -> label("stateLabel").contains("private")));
        assertFalse(fx(() -> visible("reportScroll")));
        data.empty = false;
        fx(() -> { button("refreshButton").fire(); return null; });
        awaitReport();
        accountActive = false;
        fx(() -> { button("refreshButton").fire(); return null; });
        await(() -> visible("stateBox") && label("stateLabel").contains("đăng nhập lại"));
        assertFalse(sessions.isAuthenticated());
        assertFalse(fx(() -> visible("reportScroll")));
        fx(() -> { button("refreshButton").fire(); return null; });
        await(() -> visible("stateBox") && label("stateLabel").contains("đăng nhập"));
    }

    @Test void staffCannotOpenStatisticsAndHistoryRemainsAvailable() throws Exception {
        open(RoleCode.STAFF);
        fx(() -> {
            assertFalse(toggle("statisticsNavButton").isVisible());
            assertFalse(toggle("statisticsNavButton").isManaged());
            assertTrue(toggle("historyNavButton").isVisible());
            assertThrows(SecurityException.class, () -> factory.create(StatisticsController.class));
            toggle("statisticsNavButton").fire();
            assertTrue(toggle("homeNavButton").isSelected());
            assertNull(shell.lookup("#reportScroll"));
            return null;
        });
        assertEquals(0, data.calls);
    }

    @Test void supersededAndDetachedRequestsCannotRender() throws Exception {
        open(RoleCode.ADMIN);
        awaitReport();
        CountDownLatch started = new CountDownLatch(1), release = new CountDownLatch(1);
        data.started = started; data.release = release;
        fx(() -> { button("refreshButton").fire(); return null; });
        try {
            assertTrue(started.await(5, TimeUnit.SECONDS));
            fx(() -> { toggle("todayButton").fire(); toggle("customButton").fire();
                toggle("monthButton").fire(); toggle("todayButton").fire(); return null; });
        } finally { release.countDown(); }
        LocalDate today = LocalDate.now(StatisticsService.BUSINESS_ZONE);
        await(() -> visible("reportScroll") && data.lastPeriod.start().equals(today)
                && data.lastPeriod.end().equals(today));
        CountDownLatch startedAgain = new CountDownLatch(1), releaseAgain = new CountDownLatch(1);
        data.started = startedAgain; data.release = releaseAgain;
        Label oldState = fx(() -> (Label) shell.lookup("#stateLabel"));
        fx(() -> { button("refreshButton").fire(); return null; });
        try {
            assertTrue(startedAgain.await(5, TimeUnit.SECONDS));
            fx(() -> { toggle("homeNavButton").fire(); return null; });
        } finally { releaseAgain.countDown(); }
        Thread.sleep(200);
        assertEquals("Đang tải báo cáo…", fx(oldState::getText));
        assertTrue(fx(() -> toggle("homeNavButton").isSelected()));
    }

    private void open(RoleCode role) throws Exception {
        sessions = new SessionManager();
        long id = role == RoleCode.ADMIN ? 1 : 2;
        sessions.start(new UserSession(id, "test", "Người kiểm thử", role));
        data = new MemoryStatistics();
        AccountRepository accounts = (AccountRepository) Proxy.newProxyInstance(
                AccountRepository.class.getClassLoader(), new Class<?>[]{AccountRepository.class},
                (proxy, method, args) -> {
                    if (!method.getName().equals("findById")) throw new UnsupportedOperationException();
                    return Optional.of(new UserAccountDetails(new UserAccount(id, id, "test", "hash",
                            "Người kiểm thử", accountActive, null), new Role(id, role.name(), role.name())));
                });
        StatisticsService service = new StatisticsService(data, accounts, sessions);
        fx(() -> {
            stage = new Stage();
            AppNavigator navigator = new AppNavigator(stage);
            factory = new AppControllerFactory(null, null, null, null, null, null, null, null,
                    null, service, sessions, navigator);
            navigator.setControllerFactory(factory);
            shell = navigator.load("/fxml/main.fxml");
            stage.setScene(new Scene(shell, 1360, 780));
            stage.show();
            if (role == RoleCode.ADMIN) toggle("statisticsNavButton").fire();
            return null;
        });
    }

    private void awaitReport() throws Exception { await(() -> visible("reportScroll")); }
    private boolean visible(String id) { var node = shell.lookup("#" + id); return node != null && node.isVisible(); }
    private String label(String id) { return ((Label) shell.lookup("#" + id)).getText(); }
    private ToggleButton toggle(String id) { return (ToggleButton) shell.lookup("#" + id); }
    private Button button(String id) { return (Button) shell.lookup("#" + id); }
    private DatePicker date(String id) { return (DatePicker) shell.lookup("#" + id); }
    @SuppressWarnings("unchecked") private ComboBox<StatisticsGranularity> grouping() {
        return (ComboBox<StatisticsGranularity>) shell.lookup("#grouping");
    }
    @SuppressWarnings("unchecked") private LineChart<Number, Number> line() {
        return (LineChart<Number, Number>) shell.lookup("#revenueChart");
    }
    private PieChart pie() { return (PieChart) shell.lookup("#paymentChart"); }
    @SuppressWarnings("unchecked") private TableView<BestSellingFood> table() {
        return (TableView<BestSellingFood>) shell.lookup("#topTable");
    }

    private static void await(Callable<Boolean> condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (System.nanoTime() < deadline) {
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
        assertTrue(done.await(10, TimeUnit.SECONDS), "JavaFX task timed out");
        if (failure.get() instanceof Exception e) throw e;
        if (failure.get() != null) throw new AssertionError(failure.get());
        return result.get();
    }

    private static final class MemoryStatistics implements StatisticsRepository {
        volatile int calls;
        volatile boolean empty, zeroRevenue;
        volatile StatisticsPeriod lastPeriod;
        volatile SQLException failure;
        volatile CountDownLatch started, release;
        private static BigDecimal amount(long n) { return BigDecimal.valueOf(n).setScale(2); }
        @Override public StatisticsReport load(StatisticsPeriod period, StatisticsGranularity granularity,
                                               int limit) throws SQLException {
            calls++;
            lastPeriod = period;
            CountDownLatch signal = started;
            if (signal != null) {
                started = null;
                signal.countDown();
                try {
                    if (!release.await(10, TimeUnit.SECONDS)) throw new SQLException("Test timed out");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt(); throw new SQLException(e);
                }
            }
            if (failure != null) { SQLException e = failure; failure = null; throw e; }
            if (empty) return new StatisticsReport(period, granularity,
                    RevenueOverview.of(amount(0), amount(0), amount(0), 0, 0), List.of(), List.of(), List.of());
            if (zeroRevenue) return new StatisticsReport(period, granularity,
                    RevenueOverview.of(amount(100), amount(100), amount(0), 1, 1), List.of(),
                    List.of(new PaymentStatistics(PaymentMethod.CASH, 1, amount(0))), List.of());
            LocalDate point = granularity == StatisticsGranularity.DAY ? period.start() : period.start().withDayOfMonth(1);
            return new StatisticsReport(period, granularity,
                    RevenueOverview.of(amount(1100), amount(100), amount(1000), 2, 3),
                    List.of(new RevenuePoint(point, amount(1000), 2)),
                    List.of(new PaymentStatistics(PaymentMethod.CASH, 1, amount(600)),
                            new PaymentStatistics(PaymentMethod.TRANSFER_SIMULATED, 1, amount(400))),
                    List.of(new BestSellingFood(1, "Món lịch sử", 2, amount(700)),
                            new BestSellingFood(2, "Món khác", 1, amount(400))));
        }
    }
}
