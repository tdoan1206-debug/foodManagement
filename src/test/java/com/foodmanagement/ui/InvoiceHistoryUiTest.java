package com.foodmanagement.ui;

import com.foodmanagement.dao.AccountRepository;
import com.foodmanagement.dao.InvoiceRepository;
import com.foodmanagement.model.*;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import com.foodmanagement.service.InvoiceHistoryService;
import com.foodmanagement.service.InvoicePdfService;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class InvoiceHistoryUiTest {
    @TempDir Path temporary;
    private Stage stage;
    private Parent shell;
    private SessionManager sessions;
    private MemoryInvoices invoices;
    private ExportActions actions;

    @BeforeAll static void startToolkit() throws Exception {
        CountDownLatch ready = new CountDownLatch(1);
        Platform.startup(() -> { Platform.setImplicitExit(false); ready.countDown(); });
        assertTrue(ready.await(10, TimeUnit.SECONDS));
    }

    @AfterAll static void stopToolkit() { Platform.exit(); }

    @AfterEach void closeStage() throws Exception {
        if (stage != null) fx(() -> {
            for (Window window : List.copyOf(Window.getWindows())) {
                if (window instanceof Stage s) s.hide();
            }
            return null;
        });
    }

    @Test void adminCanFilterPageClearAndRecoverFromErrors() throws Exception {
        open(RoleCode.ADMIN);
        await(() -> label("countLabel").equals("25 hóa đơn"));
        assertTrue(fx(() -> toggle("historyNavButton").isSelected()));
        assertEquals("Trang 1 / 2", fx(() -> label("pageLabel")));
        assertTrue(fx(() -> button("previousButton").isDisabled()));
        fx(() -> { button("nextButton").fire(); return null; });
        await(() -> label("pageLabel").equals("Trang 2 / 2"));
        assertEquals("21–25 trên 25", fx(() -> label("rangeLabel")));
        assertTrue(fx(() -> button("nextButton").isDisabled()));
        assertEquals(1, invoices.lastQuery.pageIndex());
        snapshot(shell, "history-list");

        fx(() -> {
            field().setText("INV-25");
            date("startDate").setValue(LocalDate.of(2026, 12, 25));
            date("endDate").setValue(LocalDate.of(2026, 12, 25));
            combo().setValue("Chuyển khoản");
            button("applyButton").fire();
            return null;
        });
        await(() -> label("countLabel").equals("1 hóa đơn"));
        assertEquals("Trang 1 / 1", fx(() -> label("pageLabel")));
        assertEquals(PaymentMethod.TRANSFER_SIMULATED, invoices.lastQuery.paymentMethod());
        assertEquals(LocalDate.of(2026, 12, 26).atStartOfDay(), invoices.lastQuery.toExclusive());
        assertEquals("INV-25", invoices.lastQuery.invoiceNumber());

        int calls = invoices.calls;
        fx(() -> { date("endDate").setValue(LocalDate.of(2026, 12, 24)); button("applyButton").fire(); return null; });
        assertTrue(fx(() -> label("statusLabel").contains("Ngày bắt đầu")));
        assertEquals(calls, invoices.calls);
        fx(() -> { button("clearButton").fire(); return null; });
        await(() -> label("countLabel").equals("25 hóa đơn"));
        assertEquals("", fx(() -> field().getText()));
        assertNull(fx(() -> date("startDate").getValue()));
        assertEquals("Tất cả", fx(() -> combo().getValue()));
        fx(() -> { combo().setValue("Tiền mặt"); button("applyButton").fire(); return null; });
        await(() -> label("countLabel").equals("24 hóa đơn"));
        assertEquals(PaymentMethod.CASH, invoices.lastQuery.paymentMethod());

        fx(() -> { field().setText("missing"); field().fireEvent(new javafx.event.ActionEvent()); return null; });
        await(() -> label("countLabel").equals("0 hóa đơn"));
        assertEquals("Trang 0 / 0", fx(() -> label("pageLabel")));
        assertTrue(fx(() -> button("nextButton").isDisabled() && button("previousButton").isDisabled()));
        assertEquals("Không có hóa đơn phù hợp bộ lọc.", fx(() -> ((Label) table().getPlaceholder()).getText()));

        invoices.failure = new SQLException("private connection string", "08001");
        fx(() -> { button("clearButton").fire(); return null; });
        await(() -> label("statusLabel").contains("Không thể kết nối"));
        assertFalse(fx(() -> label("statusLabel").contains("private")));
        fx(() -> { button("refreshButton").fire(); return null; });
        await(() -> label("countLabel").equals("25 hóa đơn"));

        fx(() -> { button("nextButton").fire(); return null; });
        await(() -> label("pageLabel").equals("Trang 2 / 2"));
        invoices.limit = 4;
        fx(() -> { button("refreshButton").fire(); return null; });
        await(() -> label("pageLabel").equals("Trang 1 / 1"));
        assertEquals(0, invoices.lastQuery.pageIndex());
    }

    @Test void staffCanReadAnotherCashiersSnapshotExportCancelAndReturn() throws Exception {
        open(RoleCode.STAFF);
        await(() -> label("countLabel").equals("25 hóa đơn"));
        Stage dialog = openFirstDetail();
        await(() -> dialog.getScene().getRoot().lookup("#numberLabel") instanceof Label l && l.getText().equals("INV-25"));
        assertEquals("Thu ngân khác", fx(() -> dialogLabel(dialog, "cashierLabel")));
        assertEquals("Món đã ngừng bán", fx(() -> lineTable(dialog).getItems().getFirst().foodNameSnapshot()));
        assertEquals(new BigDecimal("100.00"), fx(() -> lineTable(dialog).getItems().getFirst().unitPrice()));
        assertFalse(fx(() -> dialog.getScene().getRoot().lookup("#cashSection").isVisible()));
        snapshot(dialog.getScene().getRoot(), "history-detail");

        fx(() -> { dialogButton(dialog, "exportButton").fire(); return null; });
        assertEquals("HoaDon-INV-25.pdf", actions.suggested);
        assertEquals(1, invoices.exportsRead);
        assertFalse(Files.exists(temporary.resolve("receipt.pdf")));
        actions.destination = temporary.resolve("receipt");
        fx(() -> { dialogButton(dialog, "exportButton").fire(); return null; });
        await(() -> dialogLabel(dialog, "statusLabel").contains("thành công"));
        Path pdf = temporary.resolve("receipt.pdf");
        assertTrue(Files.size(pdf) > 100);
        byte[] original = Files.readAllBytes(pdf);
        assertEquals("%PDF", new String(original, 0, 4, java.nio.charset.StandardCharsets.US_ASCII));
        fx(() -> { dialogButton(dialog, "exportButton").fire(); return null; });
        await(() -> dialogLabel(dialog, "statusLabel").contains("tồn tại"));
        assertArrayEquals(original, Files.readAllBytes(pdf));
        fx(() -> { dialogButton(dialog, "openButton").fire(); return null; });
        await(() -> dialogLabel(dialog, "statusLabel").contains("Đã mở"));
        assertEquals(pdf.toAbsolutePath(), actions.opened);
        fx(() -> { dialogButton(dialog, "closeButton").fire(); return null; });
        assertEquals("Trang 1 / 2", fx(() -> label("pageLabel")));
        assertTrue(fx(() -> toggle("historyNavButton").isSelected()));
        fx(() -> { toggle("homeNavButton").fire(); return null; });
        assertTrue(fx(() -> toggle("homeNavButton").isSelected()));
        fx(() -> { toggle("historyNavButton").fire(); return null; });
        await(() -> label("countLabel").equals("25 hóa đơn"));
    }

    @Test void expiredSessionAndMissingDetailAreHandled() throws Exception {
        open(RoleCode.STAFF);
        await(() -> label("countLabel").equals("25 hóa đơn"));
        invoices.missing = true;
        Stage dialog = openFirstDetail();
        await(() -> dialogLabel(dialog, "statusLabel").contains("Không tìm thấy"));
        assertTrue(fx(() -> dialogButton(dialog, "exportButton").isDisabled()));
        fx(() -> { dialogButton(dialog, "closeButton").fire(); return null; });
        sessions.end();
        fx(() -> { button("refreshButton").fire(); return null; });
        await(() -> label("statusLabel").contains("đăng nhập"));
        assertTrue(fx(() -> table().getItems().isEmpty()));
        assertThrows(SecurityException.class, () -> fx(() ->
                factory.create(com.foodmanagement.ui.controller.InvoiceHistoryController.class)));
    }

    @Test void cashDetailAndAppliedFiltersSurviveClosingTheDialog() throws Exception {
        open(RoleCode.ADMIN);
        await(() -> label("countLabel").equals("25 hóa đơn"));
        fx(() -> {
            date("startDate").setValue(LocalDate.of(2026, 12, 22));
            date("endDate").setValue(LocalDate.of(2026, 12, 24));
            combo().setValue("Tiền mặt");
            button("applyButton").fire();
            return null;
        });
        await(() -> label("countLabel").equals("3 hóa đơn"));
        Stage dialog = openDetail(24);
        await(() -> dialogLabel(dialog, "numberLabel").equals("INV-24"));
        assertTrue(fx(() -> dialog.getScene().getRoot().lookup("#cashSection").isVisible()));
        assertEquals("100 ₫", fx(() -> dialogLabel(dialog, "receivedLabel")));
        fx(() -> { dialogButton(dialog, "closeButton").fire(); return null; });
        assertEquals("3 hóa đơn", fx(() -> label("countLabel")));
        assertEquals(LocalDate.of(2026, 12, 22), fx(() -> date("startDate").getValue()));
        assertEquals("Tiền mặt", fx(() -> combo().getValue()));
    }

    @Test void detachedViewIgnoresAnOlderQuery() throws Exception {
        open(RoleCode.STAFF);
        await(() -> label("countLabel").equals("25 hóa đơn"));
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        invoices.release = release;
        invoices.started = started;
        Label oldStatus = fx(() -> (Label) shell.lookup("#statusLabel"));
        fx(() -> { button("refreshButton").fire(); return null; });
        try {
            assertTrue(started.await(5, TimeUnit.SECONDS));
            fx(() -> {
                assertTrue(button("refreshButton").isDisabled());
                toggle("homeNavButton").fire();
                toggle("historyNavButton").fire();
                return null;
            });
            invoices.limit = 3;
        } finally {
            release.countDown();
        }
        await(() -> label("countLabel").equals("3 hóa đơn"));
        assertEquals("Đang tải danh sách hóa đơn…", fx(oldStatus::getText));
    }

    @Test void minimumDesktopSizeKeepsFiltersAndTableAccessible() throws Exception {
        open(RoleCode.ADMIN);
        await(() -> label("countLabel").equals("25 hóa đơn"));
        fx(() -> { stage.setWidth(1000); stage.setHeight(600); return null; });
        await(() -> shell.getScene().getWidth() < 1000 && shell.getScene().getWidth() > 900);
        fx(() -> {
            shell.applyCss();
            shell.layout();
            assertTrue(button("applyButton").localToScene(button("applyButton").getBoundsInLocal()).getMaxX()
                    <= shell.getScene().getWidth());
            assertTrue(button("nextButton").localToScene(button("nextButton").getBoundsInLocal()).getMaxY()
                    <= shell.getScene().getHeight());
            table().scrollToColumn(table().getColumns().getLast());
            return null;
        });
        snapshot(shell, "history-minimum");
        await(() -> {
            var action = shell.lookup("#history-detail-25");
            if (action == null) return false;
            var actionBounds = action.localToScene(action.getBoundsInLocal());
            var tableBounds = table().localToScene(table().getBoundsInLocal());
            return actionBounds.getMaxX() <= tableBounds.getMaxX()
                    && ((Button) action).getWidth() >= ((Button) action).prefWidth(-1) - 1;
        });
        Stage dialog = openDetail(25);
        await(() -> dialogLabel(dialog, "numberLabel").equals("INV-25"));
        assertTrue(fx(() -> dialogButton(dialog, "closeButton").isVisible()));
    }

    private AppControllerFactory factory;

    private void open(RoleCode role) throws Exception {
        sessions = new SessionManager();
        sessions.start(new UserSession(role == RoleCode.ADMIN ? 1 : 2, "test", "Người kiểm thử", role));
        invoices = new MemoryInvoices();
        actions = new ExportActions();
        AccountRepository accounts = (AccountRepository) java.lang.reflect.Proxy.newProxyInstance(
                AccountRepository.class.getClassLoader(), new Class<?>[]{AccountRepository.class},
                (proxy, method, args) -> {
                    if (!method.getName().equals("findById")) throw new UnsupportedOperationException();
                    long id = (long) args[0];
                    RoleCode actual = id == 1 ? RoleCode.ADMIN : RoleCode.STAFF;
                    return Optional.of(new UserAccountDetails(new UserAccount(id, id, "test", "hash",
                            "Người kiểm thử", true, null), new Role(id, actual.name(), actual.name())));
                });
        InvoicePdfService pdf = new InvoicePdfService((id, order, cashier) ->
                Optional.of(new InvoicePdfMetadata("Bàn Lá", "Thu ngân khác")));
        InvoiceHistoryService service = new InvoiceHistoryService(invoices, accounts, sessions, pdf);
        fx(() -> {
            stage = new Stage();
            AppNavigator navigator = new AppNavigator(stage);
            factory = new AppControllerFactory(null, null, null, null, null, null, null, null,
                    service, sessions, navigator, pdf, actions);
            navigator.setControllerFactory(factory);
            shell = navigator.load("/fxml/main.fxml");
            stage.setScene(new Scene(shell, 1380, 800));
            stage.show();
            toggle("historyNavButton").fire();
            return null;
        });
    }

    private Stage openFirstDetail() throws Exception {
        return openDetail(25);
    }

    private Stage openDetail(int id) throws Exception {
        fx(() -> {
            shell.applyCss();
            shell.layout();
            TableView<InvoiceHistoryEntry> table = table();
            table.scrollToColumn(table.getColumns().getLast());
            shell.applyCss();
            shell.layout();
            return null;
        });
        await(() -> !shell.lookupAll(".history-detail-button").isEmpty());
        fx(() -> {
            Button first = (Button) shell.lookup("#history-detail-" + id);
            assertNotNull(first);
            first.fire();
            return null;
        });
        return fx(() -> Window.getWindows().stream().filter(w -> w instanceof Stage s
                && "Chi tiết hóa đơn".equals(s.getTitle())).map(Stage.class::cast).findFirst().orElseThrow());
    }

    private Button button(String id) { return (Button) shell.lookup("#" + id); }
    private ToggleButton toggle(String id) { return (ToggleButton) shell.lookup("#" + id); }
    private String label(String id) { return ((Label) shell.lookup("#" + id)).getText(); }
    private TextField field() { return (TextField) shell.lookup("#invoiceSearch"); }
    private DatePicker date(String id) { return (DatePicker) shell.lookup("#" + id); }
    @SuppressWarnings("unchecked") private ComboBox<String> combo() { return (ComboBox<String>) shell.lookup("#paymentFilter"); }
    @SuppressWarnings("unchecked") private TableView<InvoiceHistoryEntry> table() {
        return (TableView<InvoiceHistoryEntry>) shell.lookup("#invoiceTable");
    }
    private static String dialogLabel(Stage s, String id) { return ((Label) s.getScene().getRoot().lookup("#" + id)).getText(); }
    private static Button dialogButton(Stage s, String id) { return (Button) s.getScene().getRoot().lookup("#" + id); }
    @SuppressWarnings("unchecked") private static TableView<OrderDetail> lineTable(Stage s) {
        return (TableView<OrderDetail>) s.getScene().getRoot().lookup("#linesTable");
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

    private static void snapshot(Parent root, String name) throws Exception {
        if (!Boolean.getBoolean("foodmanagement.uiReview")) return;
        var image = fx(() -> {
            root.applyCss();
            root.layout();
            var snapshot = root.snapshot(null, null);
            int width = (int) snapshot.getWidth(), height = (int) snapshot.getHeight();
            var buffer = new java.awt.image.BufferedImage(width, height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            var pixels = snapshot.getPixelReader();
            for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) buffer.setRGB(x, y, pixels.getArgb(x, y));
            return buffer;
        });
        Path dir = Path.of("target", "ui-review");
        Files.createDirectories(dir);
        ImageIO.write(image, "png", dir.resolve(name + ".png").toFile());
    }

    private static final class ExportActions implements InvoicePdfExportActions {
        volatile Path destination;
        volatile Path opened;
        volatile String suggested;
        @Override public Path chooseDestination(Window owner, String name) { suggested = name; return destination; }
        @Override public void openWithSystemApplication(Path path) { opened = path; }
    }

    private static final class MemoryInvoices implements InvoiceRepository {
        volatile InvoiceHistoryQuery lastQuery;
        volatile int calls, limit = 25, exportsRead;
        volatile boolean missing;
        volatile SQLException failure;
        volatile CountDownLatch started, release;
        private Invoice invoice(int n) {
            var amount = new BigDecimal("100.00");
            return new Invoice(n, "INV-" + n, n, 99, amount, BigDecimal.ZERO.setScale(2), amount,
                    amount, BigDecimal.ZERO.setScale(2), n == 25 ? PaymentMethod.TRANSFER_SIMULATED : PaymentMethod.CASH,
                    LocalDateTime.of(2026, 12, n, 12, 30));
        }
        @Override public InvoiceHistoryPage searchPaidHistory(InvoiceHistoryQuery q) throws SQLException {
            calls++;
            lastQuery = q;
            int currentLimit = limit;
            CountDownLatch signal = started;
            if (signal != null) {
                started = null;
                signal.countDown();
                try {
                    if (!release.await(10, TimeUnit.SECONDS)) throw new SQLException("Test query timed out");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new SQLException(e);
                }
            }
            if (failure != null) { SQLException e = failure; failure = null; throw e; }
            List<InvoiceHistoryEntry> found = new ArrayList<>();
            for (int n = currentLimit; n >= 1; n--) {
                Invoice i = invoice(n);
                if (q.invoiceNumber() != null && !i.invoiceNumber().contains(q.invoiceNumber())) continue;
                if (q.fromInclusive() != null && i.paidAt().isBefore(q.fromInclusive())) continue;
                if (q.toExclusive() != null && !i.paidAt().isBefore(q.toExclusive())) continue;
                if (q.paymentMethod() != null && i.paymentMethod() != q.paymentMethod()) continue;
                found.add(new InvoiceHistoryEntry(i, "Bàn Lá", "Thu ngân khác"));
            }
            int from = Math.min(q.pageIndex() * q.pageSize(), found.size());
            int to = Math.min(from + q.pageSize(), found.size());
            return new InvoiceHistoryPage(found.subList(from, to), found.size(), q.pageIndex(), q.pageSize());
        }
        @Override public Optional<InvoiceHistoryDetails> findPaidHistoryById(long id) {
            exportsRead++;
            if (missing) return Optional.empty();
            Invoice i = invoice((int) id);
            var line = new OrderDetail(id, id, 1, "Món đã ngừng bán", 1, new BigDecimal("100.00"), "Ít muối");
            var order = new FoodOrder(id, 1, 99, OrderStatus.PAID, i.paidAt().minusHours(1), i.paidAt());
            return Optional.of(new InvoiceHistoryDetails(new InvoiceDetails(i, List.of(line)), order, "Bàn Lá", "Thu ngân khác"));
        }
        @Override public OrderPricingSnapshot findPricingSnapshotByOrderId(long id) { throw new UnsupportedOperationException(); }
        @Override public InvoiceDetails settle(PaymentRequest request, long actor, RoleCode role) { throw new UnsupportedOperationException(); }
        @Override public Optional<InvoiceDetails> findById(long id) { throw new UnsupportedOperationException(); }
        @Override public Optional<InvoiceDetails> findByOrderId(long id) { throw new UnsupportedOperationException(); }
    }
}
