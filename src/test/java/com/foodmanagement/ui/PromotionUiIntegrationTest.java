package com.foodmanagement.ui;

import com.foodmanagement.dao.AccountRepository;
import com.foodmanagement.dao.PromotionDeleteResult;
import com.foodmanagement.dao.PromotionRepository;
import com.foodmanagement.model.AccountSummary;
import com.foodmanagement.model.Promotion;
import com.foodmanagement.model.Role;
import com.foodmanagement.model.UserAccount;
import com.foodmanagement.model.UserAccountDetails;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import com.foodmanagement.service.PromotionService;
import com.foodmanagement.ui.controller.PromotionFormController;
import com.foodmanagement.ui.controller.PromotionsController;
import javafx.animation.AnimationTimer;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Isolated JavaFX checks for promotion navigation and forms. */
@EnabledIfSystemProperty(named = "foodmanagement.integrationTest", matches = "true")
class PromotionUiIntegrationTest {
    private static final AtomicLong IDS = new AtomicLong(100);

    @BeforeAll
    static void startJavaFx() throws Exception {
        CountDownLatch ready = new CountDownLatch(1);
        Platform.startup(() -> {
            Platform.setImplicitExit(false);
            ready.countDown();
        });
        assertTrue(ready.await(10, TimeUnit.SECONDS), "JavaFX toolkit did not start");
    }

    @AfterAll
    static void stopJavaFx() {
        Platform.exit();
    }

    @AfterEach
    void closeStages() throws Exception {
        fx(() -> {
            for (Window window : new ArrayList<>(Window.getWindows())) {
                if (window instanceof Stage stage) stage.close();
            }
            return null;
        });
    }

    @Test
    @Timeout(value = 50, unit = TimeUnit.SECONDS)
    void adminNavigatesSearchesFiltersAndSeesActualPromotionState() throws Exception {
        LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0);
        InMemoryPromotions repository = new InMemoryPromotions(List.of(
                promotion(1, "Cà phê sáng", now.minusDays(1), now.plusDays(1), true),
                promotion(2, "Ưu đãi cuối tuần", now.plusDays(1), now.plusDays(2), true),
                promotion(3, "Ưu đãi đã qua", now.minusDays(2), now.minusDays(1), true),
                promotion(4, "Ưu đãi tạm dừng", now.minusDays(1), now.plusDays(1), false)));
        UiFixture fixture = launch(RoleCode.ADMIN, repository);

        awaitFxCondition(() -> fx(() -> "4 / 4 khuyến mại".equals(
                text(fixture.currentView(), "#resultLabel"))), "Promotion list did not load");
        fx(() -> {
            assertTrue(((ToggleButton) fixture.shell().lookup("#promotionsNavButton")).isVisible());
            assertEquals("Khuyến mại", text(fixture.shell(), "#sectionTitle"));
            TableView<?> table = (TableView<?>) fixture.currentView().lookup("#promotionTable");
            assertEquals(4, table.getItems().size());
            assertEquals("Đang hiệu lực", table.getColumns().get(5).getCellData(0));
            assertEquals("Chưa bắt đầu", table.getColumns().get(5).getCellData(1));
            assertEquals("Đã hết hạn", table.getColumns().get(5).getCellData(2));
            assertEquals("Đang tắt", table.getColumns().get(5).getCellData(3));
            assertEquals("Quản lý khuyến mại", text(fixture.currentView(), ".content-title"));
            return null;
        });
        captureAt(fixture, 1000, 640, "promotions-1000.png");
        captureAt(fixture, 1280, 720, "promotions-1280.png");

        fx(() -> {
            ((TextField) fixture.currentView().lookup("#searchField")).setText("ca phe sang");
            return null;
        });
        awaitFxCondition(() -> fx(() -> ((TableView<?>) fixture.currentView().lookup("#promotionTable"))
                .getItems().size() == 1), "Accent-insensitive promotion search did not filter the list");
        assertEquals("Cà phê sáng", fx(() -> ((Promotion) ((TableView<?>) fixture.currentView()
                .lookup("#promotionTable")).getItems().get(0)).name()));

        fx(() -> {
            ((TextField) fixture.currentView().lookup("#searchField")).clear();
            ((ComboBox<String>) fixture.currentView().lookup("#statusFilter")).setValue("Đã tắt");
            return null;
        });
        awaitFxCondition(() -> fx(() -> ((TableView<?>) fixture.currentView().lookup("#promotionTable"))
                .getItems().size() == 1), "Promotion activation filter did not apply");
        fx(() -> {
            TableView<?> table = (TableView<?>) fixture.currentView().lookup("#promotionTable");
            assertEquals("Ưu đãi tạm dừng", ((Promotion) table.getItems().get(0)).name());
            ((TextField) fixture.currentView().lookup("#searchField")).setText("khong co ket qua");
            assertTrue(fixture.currentView().lookup("#emptyStateBox").isVisible());
            ((TextField) fixture.currentView().lookup("#searchField")).clear();
            fixture.repository().failRead = true;
            ((Button) fixture.currentView().lookup("#refreshButton")).fire();
            return null;
        });
        awaitFxCondition(() -> fx(() -> fixture.currentView().lookup("#errorStateBox").isVisible()),
                "A failed database read did not show the error state");
        fx(() -> {
            String error = text(fixture.currentView(), "#errorMessageLabel");
            assertEquals("Đã xảy ra lỗi khi xử lý yêu cầu. Vui lòng thử lại.", error);
            assertFalse(error.contains("SQL"));
            return null;
        });
    }

    @Test
    @Timeout(value = 40, unit = TimeUnit.SECONDS)
    void promotionFormPreservesInputOnBusinessFailureAndStaffIsBlocked() throws Exception {
        LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0);
        InMemoryPromotions repository = new InMemoryPromotions(List.of(
                promotion(5, "Cà phê sáng", now.minusDays(1), now.plusDays(1), true)));
        UiFixture admin = launch(RoleCode.ADMIN, repository);
        fx(() -> {
            admin.navigator().openModal("/fxml/promotion-form.fxml", "Thêm khuyến mại", 520,
                    PromotionFormController.class, controller -> controller.configureCreate(() -> { }));
            return null;
        });
        Stage formStage = fx(() -> Window.getWindows().stream().filter(Stage.class::isInstance)
                .map(Stage.class::cast).filter(stage -> "Thêm khuyến mại".equals(stage.getTitle()))
                .findFirst().orElseThrow());
        fx(() -> {
            saveSnapshot(formStage.getScene().getRoot(), "promotion-form.png");
            Parent form = formStage.getScene().getRoot();
            ((Button) form.lookup("#saveButton")).fire();
            assertEquals("Tên khuyến mại là bắt buộc.", text(form, "#messageLabel"));
            ((TextField) form.lookup("#nameField")).setText("Cà phê sáng");
            ((TextField) form.lookup("#discountField")).setText("0");
            ((Button) form.lookup("#saveButton")).fire();
            assertEquals("Mức giảm phải lớn hơn 0%, không vượt quá 100% và chỉ có tối đa 2 chữ số thập phân.",
                    text(form, "#messageLabel"));
            ((TextField) form.lookup("#discountField")).setText("12,5");
            ((DatePicker) form.lookup("#startsDatePicker")).setValue(LocalDate.now().plusDays(1));
            ((TextField) form.lookup("#startsTimeField")).setText("09:00");
            ((DatePicker) form.lookup("#endsDatePicker")).setValue(LocalDate.now().plusDays(2));
            ((TextField) form.lookup("#endsTimeField")).setText("18:00");
            ((Button) form.lookup("#saveButton")).fire();
            return null;
        });
        awaitFxCondition(() -> fx(() -> "Tên khuyến mại đã tồn tại.".equals(
                text(formStage.getScene().getRoot(), "#messageLabel"))), "Duplicate-name validation was not displayed");
        fx(() -> {
            Parent form = formStage.getScene().getRoot();
            assertEquals("Cà phê sáng", ((TextField) form.lookup("#nameField")).getText());
            assertEquals("12,5", ((TextField) form.lookup("#discountField")).getText());
            assertTrue(formStage.isShowing(), "The dialog must stay open after a failed save");
            ((TextField) form.lookup("#nameField")).setText("Ưu đãi kiểm thử");
            ((CheckBox) form.lookup("#activeCheckBox")).setSelected(true);
            PauseTransition closeSuccessNotice = new PauseTransition(Duration.millis(1200));
            closeSuccessNotice.setOnFinished(event -> Window.getWindows().stream()
                    .filter(Stage.class::isInstance).map(Stage.class::cast)
                    .filter(stage -> "Đã lưu".equals(stage.getTitle())).findFirst().ifPresent(Stage::close));
            closeSuccessNotice.play();
            ((Button) form.lookup("#saveButton")).fire();
            return null;
        });
        awaitFxCondition(() -> fx(() -> repository.snapshot().size() == 2 && !formStage.isShowing()),
                "Valid promotion form did not save and close");
        Promotion created = repository.snapshot().stream()
                .filter(promotion -> "Ưu đãi kiểm thử".equals(promotion.name())).findFirst().orElseThrow();
        assertEquals(new BigDecimal("12.50"), created.discountPercent());
        assertTrue(created.active());

        fx(() -> {
            admin.navigator().openModal("/fxml/promotion-form.fxml", "Chỉnh sửa khuyến mại", 520,
                    PromotionFormController.class, controller -> controller.configureEdit(5, () -> { }));
            return null;
        });
        Stage editStage = fx(() -> Window.getWindows().stream().filter(Stage.class::isInstance)
                .map(Stage.class::cast).filter(stage -> stage.isShowing()
                        && "Chỉnh sửa khuyến mại".equals(stage.getTitle())).findFirst().orElseThrow());
        awaitFxCondition(() -> fx(() -> "Cà phê sáng".equals(((TextField) editStage.getScene().getRoot()
                .lookup("#nameField")).getText())), "Edit form did not load current promotion data");
        fx(() -> {
            Parent form = editStage.getScene().getRoot();
            assertEquals("10", ((TextField) form.lookup("#discountField")).getText());
            ((TextField) form.lookup("#nameField")).setText("Cà phê đã sửa");
            Promotion latest = repository.findById(5).orElseThrow();
            repository.update(5, latest.name(), new BigDecimal("11.00"), latest.startsAt(),
                    latest.endsAt(), latest.active());
            ((Button) form.lookup("#saveButton")).fire();
            return null;
        });
        awaitFxCondition(() -> fx(() -> "Khuyến mại đã được thay đổi ở nơi khác. Hãy hủy và mở lại để tải dữ liệu mới nhất."
                .equals(text(editStage.getScene().getRoot(), "#messageLabel"))),
                "A stale edit did not report that the promotion changed");
        fx(() -> {
            Parent form = editStage.getScene().getRoot();
            assertEquals("Cà phê đã sửa", ((TextField) form.lookup("#nameField")).getText());
            ((Button) form.lookup("#cancelButton")).fire();
            return null;
        });
        repository.deleteIfUnreferenced(5);
        fx(() -> {
            admin.navigator().openModal("/fxml/promotion-form.fxml", "Chỉnh sửa khuyến mại", 520,
                    PromotionFormController.class, controller -> controller.configureEdit(5, () -> { }));
            return null;
        });
        Stage missingStage = fx(() -> Window.getWindows().stream().filter(Stage.class::isInstance)
                .map(Stage.class::cast).filter(stage -> stage.isShowing()
                        && "Chỉnh sửa khuyến mại".equals(stage.getTitle())).findFirst().orElseThrow());
        awaitFxCondition(() -> fx(() -> "Không tìm thấy khuyến mại. Hãy tải lại danh sách trước khi tiếp tục."
                .equals(text(missingStage.getScene().getRoot(), "#messageLabel"))),
                "A deleted promotion was not reported by the edit form");
        fx(() -> {
            assertTrue(((Button) missingStage.getScene().getRoot().lookup("#saveButton")).isDisabled());
            ((Button) missingStage.getScene().getRoot().lookup("#cancelButton")).fire();
            return null;
        });

        SessionManager staffSessions = new SessionManager();
        staffSessions.start(new UserSession(2, "staff", "Nhân viên demo", RoleCode.STAFF));
        PromotionService staffService = new PromotionService(repository, new TestAccounts(RoleCode.STAFF), staffSessions);
        AppControllerFactory staffFactory = new AppControllerFactory(null, null, null, null,
                staffService, null, staffSessions, null);
        assertThrows(SecurityException.class, () -> staffFactory.create(PromotionsController.class));
        assertThrows(SecurityException.class, () -> staffFactory.create(PromotionFormController.class));
        assertThrows(SecurityException.class, staffService::findAll,
                "A STAFF caller must also be rejected at the service layer");

        UiFixture staff = launch(RoleCode.STAFF, repository);
        fx(() -> {
            assertFalse(((ToggleButton) staff.shell().lookup("#promotionsNavButton")).isVisible());
            assertFalse(((ToggleButton) staff.shell().lookup("#promotionsNavButton")).isManaged());
            assertThrows(javafx.fxml.LoadException.class,
                    () -> staff.navigator().load("/fxml/promotions.fxml"));
            return null;
        });
    }

    private static Promotion promotion(long id, String name, LocalDateTime startsAt,
                                       LocalDateTime endsAt, boolean active) {
        return new Promotion(id, name, new BigDecimal("10.00"), startsAt, endsAt, active);
    }

    private static UiFixture launch(RoleCode role, InMemoryPromotions repository) throws Exception {
        return fx(() -> {
            SessionManager sessions = new SessionManager();
            sessions.start(new UserSession(role == RoleCode.ADMIN ? 1 : 2,
                    role.name().toLowerCase(Locale.ROOT), role == RoleCode.ADMIN ? "Quản trị demo" : "Nhân viên demo", role));
            TestAccounts accounts = new TestAccounts(role);
            PromotionService service = new PromotionService(repository, accounts, sessions);
            Stage stage = new Stage();
            AppNavigator navigator = new AppNavigator(stage);
            navigator.setControllerFactory(new AppControllerFactory(null, null, null, null,
                    service, null, sessions, navigator));
            navigator.showApplication();
            Parent shell = stage.getScene().getRoot();
            ToggleButton promotionsNavigation = (ToggleButton) shell.lookup("#promotionsNavButton");
            if (role == RoleCode.ADMIN) promotionsNavigation.fire();
            return new UiFixture(stage, navigator, sessions, repository, shell);
        });
    }

    private static void awaitFxCondition(Callable<Boolean> condition, String message) throws Exception {
        if (fx(condition)) return;
        CountDownLatch completed = new CountDownLatch(1);
        AtomicReference<Boolean> matched = new AtomicReference<>(false);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        AnimationTimer timer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                try {
                    if (condition.call()) {
                        matched.set(true);
                        stop();
                        completed.countDown();
                    } else if (System.nanoTime() >= deadline) {
                        stop();
                        completed.countDown();
                    }
                } catch (Throwable exception) {
                    failure.set(exception);
                    stop();
                    completed.countDown();
                }
            }
        };
        Platform.runLater(timer::start);
        assertTrue(completed.await(11, TimeUnit.SECONDS), message + " (JavaFX pulse wait expired)");
        if (failure.get() instanceof Exception exception) throw exception;
        if (failure.get() instanceof Error error) throw error;
        if (failure.get() != null) throw new RuntimeException(failure.get());
        assertTrue(matched.get(), message);
    }

    private static <T> T fx(Callable<T> action) throws Exception {
        if (Platform.isFxApplicationThread()) return action.call();
        CountDownLatch complete = new CountDownLatch(1);
        Object[] result = new Object[1];
        Throwable[] failure = new Throwable[1];
        Platform.runLater(() -> {
            try {
                result[0] = action.call();
            } catch (Throwable throwable) {
                failure[0] = throwable;
            } finally {
                complete.countDown();
            }
        });
        assertTrue(complete.await(8, TimeUnit.SECONDS), "Timed out waiting for the JavaFX application thread");
        if (failure[0] instanceof Exception exception) throw exception;
        if (failure[0] instanceof Error error) throw error;
        if (failure[0] != null) throw new RuntimeException(failure[0]);
        @SuppressWarnings("unchecked") T value = (T) result[0];
        return value;
    }

    private static String text(Parent parent, String selector) {
        return ((Label) parent.lookup(selector)).getText();
    }

    private static void captureAt(UiFixture fixture, double width, double height, String filename) throws Exception {
        fx(() -> {
            fixture.stage().setWidth(width);
            fixture.stage().setHeight(height);
            return null;
        });
        awaitFxCondition(() -> fx(() -> Math.abs(fixture.stage().getScene().getWidth() - width) < 40),
                "The application window did not resize to " + width + "px");
        int expectedDateLength = width < 1100 ? 11 : 16;
        awaitFxCondition(() -> fx(() -> firstStartDateText(fixture).length() == expectedDateLength),
                "Promotion dates did not adapt to the resized table");
        fx(() -> {
            Parent shell = fixture.shell();
            shell.applyCss();
            shell.layout();
            Parent view = fixture.currentView();
            view.applyCss();
            view.layout();
            saveSnapshot(view, filename);
            return null;
        });
    }

    @SuppressWarnings("rawtypes")
    private static String firstStartDateText(UiFixture fixture) {
        TableView<?> table = (TableView<?>) fixture.currentView().lookup("#promotionTable");
        javafx.scene.control.TableColumn startColumn = table.getColumns().get(2);
        return table.lookupAll(".table-cell").stream()
                .filter(javafx.scene.control.TableCell.class::isInstance)
                .map(javafx.scene.control.TableCell.class::cast)
                .filter(cell -> cell.getTableColumn() == startColumn && cell.getIndex() == 0)
                .map(javafx.scene.control.TableCell::getText)
                .filter(text -> text != null && !text.isBlank())
                .findFirst().orElse("");
    }

    private static void saveSnapshot(Parent root, String filename) throws IOException {
        WritableImage snapshot = root.snapshot(null, null);
        int width = (int) Math.ceil(snapshot.getWidth());
        int height = (int) Math.ceil(snapshot.getHeight());
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        var pixels = snapshot.getPixelReader();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) image.setRGB(x, y, pixels.getArgb(x, y));
        }
        java.nio.file.Path folder = java.nio.file.Path.of("target", "ui-review");
        java.nio.file.Files.createDirectories(folder);
        ImageIO.write(image, "png", folder.resolve(filename).toFile());
    }

    private record UiFixture(Stage stage, AppNavigator navigator, SessionManager sessions,
                             InMemoryPromotions repository, Parent shell) {
        private Parent currentView() {
            javafx.scene.layout.VBox content = (javafx.scene.layout.VBox) shell.lookup("#contentArea");
            if (content.getChildren().isEmpty()) throw new IllegalStateException("No view is open.");
            return (Parent) content.getChildren().get(0);
        }
    }

    private static final class InMemoryPromotions implements PromotionRepository {
        private final List<Promotion> rows = new ArrayList<>();
        private long nextId = IDS.incrementAndGet();
        private boolean failRead;

        private InMemoryPromotions(List<Promotion> initial) {
            rows.addAll(initial);
        }

        @Override public synchronized List<Promotion> findAll() throws SQLException {
            if (failRead) throw new SQLException("test SQL details must not reach the user", "42000");
            return List.copyOf(rows);
        }
        @Override public synchronized List<Promotion> findUsableNow() {
            LocalDateTime now = LocalDateTime.now();
            return rows.stream().filter(row -> row.isUsableAt(now)).toList();
        }
        @Override public synchronized Optional<Promotion> findById(long id) {
            return rows.stream().filter(row -> row.id() == id).findFirst();
        }
        @Override public synchronized boolean isUsableNow(long id) {
            return findById(id).map(row -> row.isUsableAt(LocalDateTime.now())).orElse(false);
        }
        @Override public synchronized boolean nameExists(String name, Long exceptId) {
            return rows.stream().anyMatch(row -> row.name().equals(name)
                    && (exceptId == null || row.id() != exceptId));
        }
        @Override public synchronized long create(String name, BigDecimal discountPercent, LocalDateTime startsAt,
                                     LocalDateTime endsAt, boolean active) throws SQLException {
            if (nameExists(name, null)) throw new SQLException("duplicate", "23000", 1062);
            long id = nextId++;
            rows.add(new Promotion(id, name, discountPercent.setScale(2), startsAt, endsAt, active));
            return id;
        }
        @Override public synchronized boolean update(long id, String name, BigDecimal discountPercent, LocalDateTime startsAt,
                                        LocalDateTime endsAt, boolean active) {
            if (nameExists(name, id)) return false;
            for (int i = 0; i < rows.size(); i++) {
                if (rows.get(i).id() == id) {
                    rows.set(i, new Promotion(id, name, discountPercent.setScale(2), startsAt, endsAt, active));
                    return true;
                }
            }
            return false;
        }
        @Override public synchronized boolean setActive(long id, boolean active) {
            for (int i = 0; i < rows.size(); i++) {
                Promotion row = rows.get(i);
                if (row.id() == id) {
                    rows.set(i, new Promotion(id, row.name(), row.discountPercent(), row.startsAt(), row.endsAt(), active));
                    return true;
                }
            }
            return false;
        }
        @Override public synchronized boolean hasFoods(long id) { return false; }
        @Override public synchronized PromotionDeleteResult deleteIfUnreferenced(long id) {
            boolean removed = rows.removeIf(row -> row.id() == id);
            return removed ? PromotionDeleteResult.DELETED : PromotionDeleteResult.NOT_FOUND;
        }
        private synchronized List<Promotion> snapshot() { return List.copyOf(rows); }
    }

    private static final class TestAccounts implements AccountRepository {
        private final RoleCode currentRole;

        private TestAccounts(RoleCode currentRole) { this.currentRole = currentRole; }
        @Override public Optional<UserAccountDetails> findByUsername(String username) { return Optional.empty(); }
        @Override public Optional<UserAccountDetails> findById(long id) {
            Role role = currentRole == RoleCode.ADMIN ? new Role(1, "ADMIN", "Quản trị viên")
                    : new Role(2, "STAFF", "Nhân viên");
            UserAccount user = new UserAccount(id, role.id(), "demo", "not-used", "Tài khoản demo", true,
                    LocalDateTime.now());
            return Optional.of(new UserAccountDetails(user, role));
        }
        @Override public List<AccountSummary> search(String text, String roleCode, Boolean active) { return List.of(); }
        @Override public List<Role> findRoles() { return List.of(); }
        @Override public boolean usernameExists(String username, Long exceptId) { return false; }
        @Override public void create(String username, String passwordHash, String fullName, long roleId) { }
        @Override public void updateProfile(long id, String fullName, long roleId, long actorId) { }
        @Override public boolean replacePassword(long id, String expectedHash, String newHash) { return false; }
        @Override public void resetPassword(long id, String passwordHash) { }
        @Override public boolean setActive(long id, boolean active, long actorId) { return false; }
    }
}
