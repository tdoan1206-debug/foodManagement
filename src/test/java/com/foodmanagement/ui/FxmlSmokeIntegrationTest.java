package com.foodmanagement.ui;

import com.foodmanagement.dao.UserAccountDao;
import com.foodmanagement.dao.CategoryDao;
import com.foodmanagement.dao.CategoryDeactivationResult;
import com.foodmanagement.dao.AccountRepository;
import com.foodmanagement.dao.FoodDao;
import com.foodmanagement.dao.PromotionDao;
import com.foodmanagement.dao.RestaurantTableDeleteResult;
import com.foodmanagement.dao.RestaurantTableDao;
import com.foodmanagement.dao.RestaurantTableRepository;
import com.foodmanagement.dao.RestaurantTableStateChangeResult;
import com.foodmanagement.dao.RestaurantTableUpdateResult;
import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.model.AccountSummary;
import com.foodmanagement.model.RestaurantTable;
import com.foodmanagement.model.RestaurantTableStatus;
import com.foodmanagement.model.Role;
import com.foodmanagement.model.UserAccount;
import com.foodmanagement.model.UserAccountDetails;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import com.foodmanagement.service.AccountManagementService;
import com.foodmanagement.service.AuthenticationService;
import com.foodmanagement.service.CategoryService;
import com.foodmanagement.service.FoodService;
import com.foodmanagement.service.PromotionService;
import com.foodmanagement.service.RestaurantTableService;
import com.foodmanagement.ui.component.PasswordInput;
import com.foodmanagement.ui.UiTaskRunner;
import com.foodmanagement.ui.controller.RestaurantTablesController;
import com.foodmanagement.ui.controller.RestaurantTableFormController;
import com.foodmanagement.ui.controller.AccountFormController;
import com.foodmanagement.ui.controller.CategoryFormController;
import com.foodmanagement.ui.controller.FoodFormController;
import com.foodmanagement.ui.controller.PasswordDialogController;
import com.foodmanagement.ui.controller.PaymentDialogController;
import com.foodmanagement.model.Food;
import javafx.application.Platform;
import javafx.animation.AnimationTimer;
import javafx.animation.PauseTransition;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.control.TableView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.VBox;
import javafx.scene.layout.HBox;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.StackPane;
import javafx.fxml.FXMLLoader;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.MethodOrderer;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.SQLException;
import java.sql.Types;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class FxmlSmokeIntegrationTest {
    private UiFixture uiFixture;

    @AfterEach
    void cleanupUiFixture() throws Exception {
        if (uiFixture != null) uiFixture.cleanup();
    }

    @Test
    @Order(5)
    void paymentDialogFxmlAndCssCanBeLoadedWithoutDatabaseAccess() throws Exception {
        startJavaFxToolkit();
        Parent dialog = fx(() -> {
            FXMLLoader loader = new FXMLLoader(FxmlSmokeIntegrationTest.class.getResource("/fxml/payment.fxml"));
            loader.setControllerFactory(type -> {
                if (type == PaymentDialogController.class) return new PaymentDialogController(null, null, null);
                throw new IllegalArgumentException("Unexpected controller " + type.getName());
            });
            Parent root = loader.load();
            root.getStylesheets().add(FxmlSmokeIntegrationTest.class.getResource("/css/app.css").toExternalForm());
            new Scene(root);
            root.applyCss();
            assertNotNull(loader.getNamespace().get("totalLabel"), "The quote amount should be present in FXML");
            assertNotNull(loader.getNamespace().get("transferMethodButton"),
                    "The simulated method selector should be present in FXML");
            assertNotNull(loader.getNamespace().get("invoiceDetailsButton"),
                    "The paid invoice detail action should be present in FXML");
            assertNotNull(loader.getNamespace().get("exportInvoicePdfButton"),
                    "The PDF export action should be present in FXML");
            return root;
        });
        assertNotNull(dialog.lookup("#paymentDialogRoot"), "The payment modal root should load");
        assertNotNull(dialog.lookup("#confirmButton"), "The confirmation action should load");
        assertNotNull(dialog.lookup("#invoiceDetailsPane"), "The invoice details panel should load");
    }

    @Test
    @Order(6)
    void productionShellLogsInAndNavigatesForBothRolesOnTestDatabase() throws Exception {
        Assumptions.assumeTrue(Boolean.getBoolean("foodmanagement.integrationTest"));
        try (var connection = DatabaseConnection.open(); var statement = connection.createStatement();
             var rows = statement.executeQuery("SELECT DATABASE(), CURRENT_USER()")) {
            assertTrue(rows.next());
            assertEquals("food_management_test", rows.getString(1));
            assertTrue(rows.getString(2).startsWith("food_test@"));
        }
        startJavaFxToolkit();
        Stage stage = fx(() -> {
            Stage created = new Stage();
            new com.foodmanagement.Main().start(created);
            return created;
        });
        try {
            loginThroughScreen(stage, "admin");
            awaitFxCondition(() -> visible(stage, "#dashboardScroll"), "ADMIN dashboard did not load");
            navigateAndCheck(stage, "#salesNavButton", "#tableSelectionView");
            navigateAndCheck(stage, "#historyNavButton", "#invoiceTable");
            navigateAndCheck(stage, "#aiChatNavButton", "#messageInput");
            navigateAndCheck(stage, "#homeNavButton", "#dashboardScroll");
            navigateAndCheck(stage, "#statisticsNavButton", "#reportScroll");
            navigateAndCheck(stage, "#categoriesNavButton", "#categoryTable");
            navigateAndCheck(stage, "#foodsNavButton", "#foodTable");
            navigateAndCheck(stage, "#promotionsNavButton", "#promotionTable");
            navigateAndCheck(stage, "#tablesNavButton", "#tableTiles");
            navigateAndCheck(stage, "#accountsNavButton", "#accountTable");
            logoutThroughScreen(stage);
            loginThroughScreen(stage, "nhanvien1");
            awaitFxCondition(() -> visible(stage, "#dashboardScroll"), "STAFF dashboard did not load");
            fx(() -> {
                Parent root = stage.getScene().getRoot();
                assertFalse(root.lookup("#statisticsNavButton").isVisible());
                assertFalse(root.lookup("#accountsNavButton").isVisible());
                assertFalse(root.lookup("#categoriesNavButton").isVisible());
                assertFalse(root.lookup("#foodsNavButton").isVisible());
                assertFalse(root.lookup("#promotionsNavButton").isVisible());
                assertFalse(root.lookup("#chartSection").isVisible());
                assertFalse(root.lookup("#topSection").isVisible());
            });
            navigateAndCheck(stage, "#salesNavButton", "#tableSelectionView");
            navigateAndCheck(stage, "#historyNavButton", "#invoiceTable");
            navigateAndCheck(stage, "#aiChatNavButton", "#messageInput");
            navigateAndCheck(stage, "#homeNavButton", "#dashboardScroll");
            logoutThroughScreen(stage);
        } finally {
            fx(() -> {
                stage.getScene().setRoot(new StackPane());
                stage.close();
            });
        }
    }

    private static void loginThroughScreen(Stage stage, String username) throws Exception {
        fx(() -> {
            Parent root = stage.getScene().getRoot();
            ((TextField) root.lookup("#usernameField")).setText(username);
            PasswordInput input = (PasswordInput) root.lookup("#passwordInput");
            ((javafx.scene.control.PasswordField) input.getChildrenUnmodifiable().getFirst()).setText("Demo@123");
            ((Button) root.lookup("#loginButton")).fire();
        });
        awaitFxCondition(() -> visible(stage, "#homeNavButton"), "Login did not open the application");
    }

    private static void logoutThroughScreen(Stage stage) throws Exception {
        fx(() -> {
            MenuButton menu = (MenuButton) stage.getScene().getRoot().lookup("#accountMenu");
            menu.getItems().stream().filter(item -> "Đăng xuất".equals(item.getText()))
                    .findFirst().orElseThrow().fire();
        });
        awaitFxCondition(() -> visible(stage, "#loginButton"), "Logout did not return to login");
    }

    private static void navigateAndCheck(Stage stage, String navigation, String content) throws Exception {
        fx(() -> ((ToggleButton) stage.getScene().getRoot().lookup(navigation)).fire());
        awaitFxCondition(() -> visible(stage, content), "Route did not load: " + navigation);
    }

    private static boolean visible(Stage stage, String selector) {
        var node = stage.getScene().getRoot().lookup(selector);
        return node != null && node.isVisible();
    }

    private UiFixture createUiFixture() throws Exception {
        uiFixture = new UiFixture();
        uiFixture.prepare();
        return uiFixture;
    }

    @AfterAll
    static void stopJavaFxToolkit() {
        Platform.exit();
    }

    @Test
    @Order(1)
    void restaurantTableBoardLoadsFiltersSummarizesAndHandlesFailures() throws Exception {
        startJavaFxToolkit();
        String longTableNote = "Ghi chú phục vụ cần đọc đầy đủ — ".repeat(7);
        List<RestaurantTable> sample = List.of(
                new RestaurantTable(101, "Bàn Lá", 2, "Gần cửa sổ", true, false, null),
                new RestaurantTable(102, "Bàn Đỏ", 4, null, true, true, null),
                new RestaurantTable(103, "Bàn Sân Vườn", 8, "Ngoài hiên", false, false, null),
                new RestaurantTable(104, "Bàn Lệch", 3, longTableNote, false, true, null));

        TableBoardFixture admin = loadTableBoard(RoleCode.ADMIN, new FakeRestaurantTableRepository(sample));
        try {
            awaitFxCondition(() -> "4".equals(text(admin.root(), "#totalCountLabel")), "ADMIN table board did not load");
            assertEquals("1", fx(() -> text(admin.root(), "#availableCountLabel")));
            assertEquals("1", fx(() -> text(admin.root(), "#occupiedCountLabel")));
            assertEquals("2", fx(() -> text(admin.root(), "#inactiveCountLabel")));
            assertTrue(fx(() -> ((HBox) admin.root().lookup("#inconsistencyBanner")).isVisible()));
            assertEquals("1 bàn ngừng hoạt động vẫn có đơn OPEN",
                    fx(() -> text(admin.root(), "#inconsistencyMessageLabel")));
            TilePane tiles = (TilePane) admin.root().lookup("#tableTiles");
            assertTrue(fx(() -> ((Button) admin.root().lookup("#addButton")).isVisible()));
            assertEquals(4, fx(() -> tiles.getChildren().size()));
            assertTrue(fx(() -> tiles.lookup("#restaurant-table-101").getStyleClass().contains("table-card-available")));
            assertTrue(fx(() -> tiles.lookup("#restaurant-table-102").getStyleClass().contains("table-card-occupied")));
            assertTrue(fx(() -> tiles.lookup("#restaurant-table-103").getStyleClass().contains("table-card-inactive")));
            assertTrue(fx(() -> tiles.lookup("#restaurant-table-104").getAccessibleText().contains("Ngừng hoạt động")));
            MenuButton occupiedActions = (MenuButton) admin.root().lookup("#table-actions-102");
            assertTrue(fx(() -> occupiedActions.getItems().stream()
                    .filter(item -> item.getText() != null && item.getText().startsWith("Ngừng sử dụng"))
                    .findFirst().orElseThrow().isDisable()), "An OPEN table cannot be deactivated from the UI");
            assertTrue(fx(() -> occupiedActions.getItems().stream()
                    .filter(item -> item.getText() != null && item.getText().startsWith("Xóa"))
                    .findFirst().orElseThrow().isDisable()), "An OPEN table cannot be deleted from the UI");
            assertTrue(fx(() -> ((MenuButton) admin.root().lookup("#table-actions-104")).isDisable()),
                    "An inconsistent inactive table must remain visible but its actions must be blocked");
            fx(() -> layoutAt(admin.root(), 1280, 800));
            Parent inconsistentCard = (Parent) tiles.lookup("#restaurant-table-104");
            Label fullNote = (Label) inconsistentCard.lookup(".restaurant-table-note");
            Tooltip noteTooltip = fx(() -> fullNote.getTooltip());
            assertNotNull(noteTooltip, "Long table notes should remain available without clipping the card");
            assertEquals(longTableNote, fx(() -> noteTooltip.getText()));
            Bounds cardBounds = fx(() -> inconsistentCard.localToScene(inconsistentCard.getBoundsInLocal()));
            Bounds noteBounds = fx(() -> fullNote.localToScene(fullNote.getBoundsInLocal()));
            assertTrue(noteBounds.getMaxY() <= cardBounds.getMaxY() + 1,
                    "A long note should remain inside its table card");

            fx(() -> ((TextField) admin.root().lookup("#searchField")).setText("san"));
            assertEquals(1, fx(() -> tiles.getChildren().size()), "Name search should ignore Vietnamese accents");
            fx(() -> statusFilter(admin.root()).setValue("Ngừng hoạt động"));
            assertEquals(1, fx(() -> tiles.getChildren().size()), "Search and status filter should combine");
            fx(() -> ((TextField) admin.root().lookup("#searchField")).setText("khong-co"));
            assertTrue(fx(() -> ((VBox) admin.root().lookup("#emptyStateBox")).isVisible()));
            assertEquals("4", fx(() -> text(admin.root(), "#totalCountLabel")),
                    "Overview counts must remain based on the full dataset");

            fx(() -> {
                ((TextField) admin.root().lookup("#searchField")).clear();
                statusFilter(admin.root()).setValue("Còn trống");
            });
            assertEquals(1, fx(() -> tiles.getChildren().size()));
            fx(() -> statusFilter(admin.root()).setValue("Đang phục vụ"));
            assertEquals(1, fx(() -> tiles.getChildren().size()));
            fx(() -> statusFilter(admin.root()).setValue("Ngừng hoạt động"));
            assertEquals(2, fx(() -> tiles.getChildren().size()));

            FakeRestaurantTableRepository refreshed = admin.repository();
            refreshed.setRows(sample.subList(0, 3));
            fx(() -> {
                ((TextField) admin.root().lookup("#searchField")).clear();
                statusFilter(admin.root()).getSelectionModel().selectFirst();
                ((Button) admin.root().lookup("#refreshButton")).fire();
            });
            awaitFxCondition(() -> "3".equals(text(admin.root(), "#totalCountLabel")), "Refresh did not reload counts");
            assertEquals(3, fx(() -> tiles.getChildren().size()));
        } finally {
            closeTableBoard(admin);
        }

        TableBoardFixture empty = loadTableBoard(RoleCode.STAFF, new FakeRestaurantTableRepository(List.of()));
        try {
            awaitFxCondition(() -> ((VBox) empty.root().lookup("#emptyDataStateBox")).isVisible(),
                    "Empty table list state was not shown");
            assertEquals("0", fx(() -> text(empty.root(), "#totalCountLabel")));
        } finally {
            closeTableBoard(empty);
        }

        FakeRestaurantTableRepository retryRepo = new FakeRestaurantTableRepository(sample);
        retryRepo.failNext(new SQLException("private database details", "08001"));
        TableBoardFixture retry = loadTableBoard(RoleCode.ADMIN, retryRepo);
        try {
            awaitFxCondition(() -> ((VBox) retry.root().lookup("#errorStateBox")).isVisible(),
                    "Service failure state was not shown");
            String safeMessage = fx(() -> text(retry.root(), "#errorMessageLabel"));
            assertTrue(safeMessage.contains("Không thể kết nối cơ sở dữ liệu"));
            assertFalse(safeMessage.contains("private database details"));
            fx(() -> ((Button) retry.root().lookup("#retryButton")).fire());
            awaitFxCondition(() -> "4".equals(text(retry.root(), "#totalCountLabel")),
                    "Retry did not recover the table list");
        } finally {
            closeTableBoard(retry);
        }

        TableBoardFixture staff = loadTableBoard(RoleCode.STAFF, new FakeRestaurantTableRepository(sample));
        try {
            awaitFxCondition(() -> "4".equals(text(staff.root(), "#totalCountLabel")),
                    "STAFF should be allowed to view table status through the Service");
            assertEquals(4, fx(() -> ((TilePane) staff.root().lookup("#tableTiles")).getChildren().size()));
            assertFalse(fx(() -> ((Button) staff.root().lookup("#addButton")).isVisible()),
                    "STAFF must not see the create action");
            assertNull(fx(() -> staff.root().lookup("#table-actions-101")),
                    "STAFF must not see per-table CRUD actions");
        } finally {
            closeTableBoard(staff);
        }

        verifyStaleTableRefreshIsIgnored(sample);
    }

    @Test
    @Order(2)
    void restaurantTableFormValidatesCreatesEditsAndPreservesInputOnFailure() throws Exception {
        startJavaFxToolkit();
        List<RestaurantTable> initial = List.of(
                new RestaurantTable(41, "Bàn Mẫu", 4, "Gần cửa", true, false, null));
        FakeRestaurantTableRepository repository = new FakeRestaurantTableRepository(initial);
        SessionManager sessions = new SessionManager();
        sessions.start(new UserSession(1, "admin_test", "Quản trị kiểm thử", RoleCode.ADMIN));
        RestaurantTableService service = new RestaurantTableService(repository,
                new FakeAccountRepository(RoleCode.ADMIN), sessions);
        AtomicInteger savedCallbacks = new AtomicInteger();

        TableFormFixture create = loadTableForm(service, sessions, "Thêm bàn",
                controller -> controller.configureCreate(savedCallbacks::incrementAndGet));
        try {
            Button save = (Button) create.root().lookup("#saveButton");
            TextField name = (TextField) create.root().lookup("#nameField");
            TextField capacity = (TextField) create.root().lookup("#capacityField");
            TextArea note = (TextArea) create.root().lookup("#noteField");
            fx(() -> save.fire());
            awaitFxCondition(() -> ((Label) create.root().lookup("#nameErrorLabel")).isVisible(),
                    "Required table name should show inline validation");
            assertEquals("1", Integer.toString(repository.findAll().size()), "Validation must not write data");

            fx(() -> {
                name.setText("Bàn Mới");
                save.fire();
            });
            awaitFxCondition(() -> ((Label) create.root().lookup("#capacityErrorLabel")).isVisible(),
                    "Required capacity should show inline validation");
            fx(() -> capacity.setText("0"));
            fx(() -> save.fire());
            awaitFxCondition(() -> text(create.root(), "#capacityErrorLabel").contains("1 đến 100"),
                    "Out-of-range capacity should show an inline validation message");

            fx(() -> {
                name.setText("Bàn Mẫu");
                capacity.setText("4");
                note.setText("Nội dung cần được giữ lại");
                save.fire();
            });
            awaitFxCondition(() -> text(create.root(), "#nameErrorLabel").contains("đã tồn tại"),
                    "Duplicate name errors should be shown at the name field");
            assertEquals("Bàn Mẫu", fx(() -> { return name.getText(); }));
            assertEquals("Nội dung cần được giữ lại", fx(() -> { return note.getText(); }));

            repository.blockNextCreate();
            fx(() -> {
                name.setText("Bàn Prompt 2.4");
                capacity.setText("6");
                note.setText("Chỗ cạnh cửa sổ");
                save.fire();
            });
            assertTrue(repository.createStarted().await(5, TimeUnit.SECONDS), "The create fixture did not start");
            assertTrue(fx(() -> { return save.isDisabled(); }),
                    "The save control must be disabled while a write is running");
            fx(() -> save.fire());
            repository.releaseCreate().countDown();
            awaitFxCondition(() -> !create.stage().isShowing() && savedCallbacks.get() == 1,
                    "Successful create should close once and notify its caller");
            RestaurantTable created = repository.findAll().stream()
                    .filter(table -> "Bàn Prompt 2.4".equals(table.name())).findFirst().orElseThrow();
            assertEquals(6, created.capacity());
            assertEquals("Chỗ cạnh cửa sổ", created.note());
            assertTrue(created.active(), "New tables should default to active");
        } finally {
            closeTableForm(create);
        }

        int countBeforeCancel = repository.findAll().size();
        TableFormFixture cancel = loadTableForm(service, sessions, "Thêm bàn",
                controller -> controller.configureCreate(savedCallbacks::incrementAndGet));
        try {
            fx(() -> ((Button) cancel.root().lookup("#cancelButton")).fire());
            assertFalse(fx(() -> { return cancel.stage().isShowing(); }));
            assertEquals(countBeforeCancel, repository.findAll().size(), "Cancelling a form must not write data");
            assertEquals(1, savedCallbacks.get(), "Cancelling must not report a successful save");
        } finally {
            closeTableForm(cancel);
        }

        RestaurantTable createdBeforeEdit = createdTable(repository);
        TableFormFixture edit = loadTableForm(service, sessions, "Chỉnh sửa bàn", controller ->
                controller.configureEdit(createdBeforeEdit, savedCallbacks::incrementAndGet));
        try {
            TextField name = (TextField) edit.root().lookup("#nameField");
            TextField capacity = (TextField) edit.root().lookup("#capacityField");
            TextArea note = (TextArea) edit.root().lookup("#noteField");
            assertEquals("Bàn Prompt 2.4", fx(() -> { return name.getText(); }));
            assertEquals("6", fx(() -> { return capacity.getText(); }));
            assertEquals("Chỗ cạnh cửa sổ", fx(() -> { return note.getText(); }));
            fx(() -> {
                name.setText("Bàn Prompt 2.4 đã sửa");
                capacity.setText("8");
                note.setText("Ghi chú đã cập nhật");
                ((Button) edit.root().lookup("#saveButton")).fire();
            });
            awaitFxCondition(() -> !edit.stage().isShowing() && savedCallbacks.get() == 2,
                    "Successful update should close once and notify its caller");
            RestaurantTable updated = repository.findAll().stream()
                    .filter(table -> table.id() == createdBeforeEdit.id()).findFirst().orElseThrow();
            assertEquals("Bàn Prompt 2.4 đã sửa", updated.name());
            assertEquals(8, updated.capacity());
            assertEquals("Ghi chú đã cập nhật", updated.note());
            assertTrue(updated.active(), "Editing details must preserve the service state");
        } finally {
            closeTableForm(edit);
        }
    }

    private static RestaurantTable createdTable(FakeRestaurantTableRepository repository) throws SQLException {
        return repository.findAll().stream().filter(table -> table.name().startsWith("Bàn Prompt 2.4"))
                .findFirst().orElseThrow();
    }

    @Test
    @Order(3)
    void loginShellAccountAndPasswordViewsLoadOnJavaFx() throws Exception {
        Assumptions.assumeTrue(Boolean.getBoolean("foodmanagement.integrationTest")
                        && com.foodmanagement.config.TestDatabaseSettings.isConfigured(),
                "NOT TESTED: UI integration smoke test requires the local database environment");

        UiFixture fixture = createUiFixture();

        startJavaFxToolkit();
        CountDownLatch viewsLoaded = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        AtomicReference<Stage> stageReference = new AtomicReference<>();
        AtomicReference<AppNavigator> navigatorReference = new AtomicReference<>();
        AtomicReference<Parent> shellReference = new AtomicReference<>();
        AtomicReference<Parent> accountsReference = new AtomicReference<>();
        AtomicReference<SessionManager> sessionsReference = new AtomicReference<>();
        AtomicReference<AuthenticationService> authenticationReference = new AtomicReference<>();
        Platform.runLater(() -> {
            Stage stage = new Stage();
            stageReference.set(stage);
            try {
                UserAccountDao dao = fixture.accounts;
                SessionManager sessions = fixture.sessions;
                sessionsReference.set(sessions);
                PasswordHasher passwords = new PasswordHasher();
                AppNavigator navigator = new AppNavigator(stage);
                navigatorReference.set(navigator);
                AuthenticationService authentication = new AuthenticationService(dao, sessions, passwords);
                authenticationReference.set(authentication);
                AccountManagementService accountManagement = new AccountManagementService(dao, sessions, passwords);
                CategoryService categoryManagement = fixture.categoryManagement;
                FoodService foodManagement = fixture.foodManagement;
                PromotionService promotionManagement = new PromotionService(new PromotionDao(), dao, sessions);
                RestaurantTableService restaurantTableManagement = new RestaurantTableService(
                        new RestaurantTableDao(), dao, sessions);
                navigator.setControllerFactory(new AppControllerFactory(authentication, accountManagement,
                        categoryManagement, foodManagement, promotionManagement, restaurantTableManagement, sessions, navigator));
                navigator.showLogin();
                Parent loginRoot = stage.getScene().getRoot();
                layoutAt(loginRoot, stage.getScene().getWidth(), stage.getScene().getHeight());
                Button loginButton = (Button) loginRoot.lookup("#loginButton");
                assertWithinScene(loginButton, stage.getScene().getWidth(), stage.getScene().getHeight(), "Login button");
                saveSnapshot(loginRoot, "login.png");

                navigator.showApplication();
                Parent shell = stage.getScene().getRoot();
                layoutAt(shell, stage.getScene().getWidth(), stage.getScene().getHeight());
                saveSnapshot(shell, "overview.png");
                shellReference.set(shell);

                VBox contentArea = (VBox) shell.lookup("#contentArea");
                ToggleButton categoriesNavigation = (ToggleButton) shell.lookup("#categoriesNavButton");
                assertTrue(categoriesNavigation.isVisible(), "ADMIN must see category management navigation");
                categoriesNavigation.fire();
                Parent categories = (Parent) contentArea.getChildren().get(0);
                assertNotNull(categories.lookup("#searchField"));
                assertNotNull(categories.lookup("#statusFilter"));
                assertNotNull(categories.lookup("#categoryTable"));
                ToggleButton foodsNavigation = (ToggleButton) shell.lookup("#foodsNavButton");
                assertTrue(foodsNavigation.isVisible(), "ADMIN must see food management navigation");
                foodsNavigation.fire();
                Parent foods = (Parent) contentArea.getChildren().get(0);
                assertNotNull(foods.lookup("#searchField"));
                assertNotNull(foods.lookup("#categoryFilter"));
                assertNotNull(foods.lookup("#statusFilter"));
                assertNotNull(foods.lookup("#foodTable"));
                navigator.openModal("/fxml/category-form.fxml", "Thêm danh mục", 500,
                        CategoryFormController.class, controller -> controller.configureCreate(() -> { }));
                Stage categoryDialog = findShowingDialog("Thêm danh mục");
                assertNotNull(categoryDialog, "Category form should be opened by the controller factory");
                assertNotNull(categoryDialog.getScene().getRoot().lookup("#nameField"));
                assertNotNull(categoryDialog.getScene().getRoot().lookup("#descriptionField"));
                TextField categoryName = (TextField) categoryDialog.getScene().getRoot().lookup("#nameField");
                TextArea categoryDescription = (TextArea) categoryDialog.getScene().getRoot().lookup("#descriptionField");
                categoryName.setText("x".repeat(81));
                categoryDescription.setText("y".repeat(256));
                assertEquals(80, categoryName.getText().codePointCount(0, categoryName.getText().length()));
                assertEquals(255, categoryDescription.getText().codePointCount(0, categoryDescription.getText().length()));
                saveSnapshot(categoryDialog.getScene().getRoot(), "category-create.png");
                categoryDialog.close();
                ToggleButton accountsNavigation = (ToggleButton) shell.lookup("#accountsNavButton");
                accountsNavigation.fire();
                Parent accounts = (Parent) contentArea.getChildren().get(0);
                accountsReference.set(accounts);
                assertNotNull(accounts.lookup("#searchField"));
                assertNotNull(accounts.lookup("#roleFilter"));
                assertNotNull(accounts.lookup("#statusFilter"));
                assertNotNull(accounts.lookup("#accountTable"));
            } catch (Throwable exception) {
                failure.set(exception);
            } finally {
                if (failure.get() != null) {
                    stage.close();
                }
                viewsLoaded.countDown();
            }
        });
        assertTrue(viewsLoaded.await(20, TimeUnit.SECONDS), "JavaFX screens did not load");
        awaitUiTaskQueue();
        CountDownLatch reviewComplete = new CountDownLatch(1);
        Platform.runLater(() -> {
            Stage stage = stageReference.get();
            AppNavigator navigator = navigatorReference.get();
            Parent shell = shellReference.get();
            VBox contentArea = (VBox) shell.lookup("#contentArea");
            try {
                ToggleButton categoriesNavigation = (ToggleButton) shell.lookup("#categoriesNavButton");
                categoriesNavigation.fire();
                Parent categories = (Parent) contentArea.getChildren().get(0);
                Label categoryCount = (Label) categories.lookup("#resultLabel");
                TableView<?> categoryTable = (TableView<?>) categories.lookup("#categoryTable");
                TextField categorySearch = (TextField) categories.lookup("#searchField");
                ComboBox<?> categoryStatus = (ComboBox<?>) categories.lookup("#statusFilter");
                categorySearch.setText("UI_SMOKE_NO_MATCH_" + System.nanoTime());
                categoryStatus.getSelectionModel().select(2);
                pollForCategoryResult(categoryCount, () -> "0 danh mục".equals(categoryCount.getText()),
                        failure, reviewComplete, () -> {
                            categorySearch.clear();
                            categoryStatus.getSelectionModel().selectFirst();
                            pollForCategoryResult(categoryCount,
                                    () -> categoryCount.getText().endsWith(" danh mục") && !categoryTable.getItems().isEmpty(),
                                    failure, reviewComplete, () -> continueAfterCategoryLoad(stage, navigator, shell,
                                            contentArea, categories, fixture, sessionsReference.get(),
                                            authenticationReference.get(), failure, reviewComplete));
                        });
            } catch (Throwable exception) {
                failure.compareAndSet(null, exception);
                completeReview(reviewComplete);
            }
        });
        assertTrue(reviewComplete.await(45, TimeUnit.SECONDS), "JavaFX layout review did not finish");
        if (failure.get() != null) fail("FXML/JavaFX layout review failed", failure.get());
        CountDownLatch stageClosed = new CountDownLatch(1);
        Platform.runLater(() -> {
            stageClosed.countDown();
        });
        assertTrue(stageClosed.await(10, TimeUnit.SECONDS), "JavaFX stage did not close");
        if (failure.get() != null) fail("FXML/JavaFX view failed to load", failure.get());
    }

    @Test
    @Order(4)
    void restaurantTableCrudFlowsThroughJavaFxServiceDaoAndMySql() throws Exception {
        Assumptions.assumeTrue(Boolean.getBoolean("foodmanagement.integrationTest")
                        && com.foodmanagement.config.TestDatabaseSettings.isConfigured(),
                "NOT TESTED: full table UI integration requires the local MySQL environment");

        String fixtureName = "testday5ui_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
        String editedName = fixtureName + "_edit";
        UserAccountDao accounts = new UserAccountDao();
        RestaurantTableDao tableDao = new RestaurantTableDao();
        SessionManager sessions = new SessionManager();
        PasswordHasher passwords = new PasswordHasher();
        AuthenticationService authentication = new AuthenticationService(accounts, sessions, passwords);
        authentication.login("admin", "Demo@123");
        int initialTableCount = tableDao.findAll().size();
        ApplicationFixture app = null;
        Long tableId = null;
        Long fixtureOrderId = null;
        startJavaFxToolkit();
        try {
            app = loadAdminApplication(accounts, sessions, passwords, authentication);
            ApplicationFixture activeApp = app;
            fx(() -> ((ToggleButton) activeApp.shell().lookup("#tablesNavButton")).fire());
            awaitFxCondition(() -> Integer.toString(initialTableCount).equals(
                    text(currentTableBoard(activeApp), "#totalCountLabel")),
                    "The real application table route did not finish loading");

            fx(() -> ((Button) currentTableBoard(activeApp).lookup("#addButton")).fire());
            Stage createDialog = awaitDialog("Thêm bàn");
            CountDownLatch createResultClosed = scheduleDialogButtonClick("Quản lý bàn", "OK");
            fx(() -> {
                ((TextField) createDialog.getScene().getRoot().lookup("#nameField")).setText(fixtureName);
                ((TextField) createDialog.getScene().getRoot().lookup("#capacityField")).setText("4");
                ((TextArea) createDialog.getScene().getRoot().lookup("#noteField")).setText("Fixture UI MySQL");
                ((Button) createDialog.getScene().getRoot().lookup("#saveButton")).fire();
            });
            awaitDialogButtonClick(createResultClosed, "create table result");
            awaitUiTaskQueue();
            RestaurantTable created = awaitTableByName(tableDao, fixtureName);
            tableId = created.id();
            assertTrue(created.active());
            awaitFxCondition(() -> Integer.toString(initialTableCount + 1).equals(
                    text(currentTableBoard(activeApp), "#totalCountLabel"))
                    && currentTableBoard(activeApp).lookup("#table-actions-" + created.id()) != null,
                    "The table count and action card were not refreshed after create");

            fx(() -> ((Button) currentTableBoard(activeApp).lookup("#addButton")).fire());
            Stage duplicateDialog = awaitDialog("Thêm bàn");
            fx(() -> {
                ((TextField) duplicateDialog.getScene().getRoot().lookup("#nameField")).setText(fixtureName);
                ((TextField) duplicateDialog.getScene().getRoot().lookup("#capacityField")).setText("4");
                ((Button) duplicateDialog.getScene().getRoot().lookup("#saveButton")).fire();
            });
            awaitFxCondition(() -> text(duplicateDialog.getScene().getRoot(), "#nameErrorLabel")
                    .contains("đã tồn tại"), "A duplicate database name should be shown on the form");
            fx(() -> ((Button) duplicateDialog.getScene().getRoot().lookup("#cancelButton")).fire());

            Parent board = currentTableBoard(activeApp);
            MenuButton editActions = (MenuButton) board.lookup("#table-actions-" + created.id());
            fx(() -> editActions.getItems().stream().filter(item -> "Chỉnh sửa thông tin".equals(item.getText()))
                    .findFirst().orElseThrow().fire());
            Stage editDialog = awaitDialog("Chỉnh sửa bàn");
            CountDownLatch editResultClosed = scheduleDialogButtonClick("Quản lý bàn", "OK");
            fx(() -> {
                ((TextField) editDialog.getScene().getRoot().lookup("#nameField")).setText(editedName);
                ((TextField) editDialog.getScene().getRoot().lookup("#capacityField")).setText("6");
                ((TextArea) editDialog.getScene().getRoot().lookup("#noteField")).setText("Updated by UI fixture");
                ((Button) editDialog.getScene().getRoot().lookup("#saveButton")).fire();
            });
            awaitDialogButtonClick(editResultClosed, "edit table result");
            awaitUiTaskQueue();
            RestaurantTable updated = awaitTableByName(tableDao, editedName);
            assertEquals(created.id(), updated.id(), "Editing must preserve the table-to-order identity");
            assertEquals(6, updated.capacity());
            assertEquals("Updated by UI fixture", updated.note());
            awaitFxCondition(() -> currentTableBoard(activeApp).lookup("#restaurant-table-" + created.id()) != null,
                    "The updated table card was not reloaded");

            fx(() -> {
                Parent currentBoard = currentTableBoard(activeApp);
                ((TextField) currentBoard.lookup("#searchField")).setText(editedName);
                statusFilter(currentBoard).getSelectionModel().select("Còn trống");
                ((Button) currentBoard.lookup("#refreshButton")).fire();
            });
            awaitFxCondition(() -> text(currentTableBoard(activeApp), "#resultLabel")
                    .equals("Hiển thị 1 trên " + (initialTableCount + 1) + " bàn"),
                    "Search and status filters did not survive refresh");
            assertEquals(editedName, fx(() -> ((TextField) currentTableBoard(activeApp)
                    .lookup("#searchField")).getText()));
            assertEquals("Còn trống", fx(() -> statusFilter(currentTableBoard(activeApp)).getValue()));

            long adminId = sessions.requireSession().accountId();
            fixtureOrderId = insertTableOrder(created.id(), adminId, "OPEN");
            fx(() -> {
                Parent currentBoard = currentTableBoard(activeApp);
                statusFilter(currentBoard).getSelectionModel().selectFirst();
                ((Button) currentBoard.lookup("#refreshButton")).fire();
            });
            awaitFxCondition(() -> currentTableBoard(activeApp).lookup("#restaurant-table-" + created.id()) != null
                    && currentTableBoard(activeApp).lookup("#restaurant-table-" + created.id()).getStyleClass()
                    .contains("table-card-occupied"), "An OPEN fixture order did not mark the real UI card occupied");
            MenuButton occupiedActions = (MenuButton) currentTableBoard(activeApp)
                    .lookup("#table-actions-" + created.id());
            assertTrue(fx(() -> occupiedActions.getItems().stream()
                    .filter(item -> item.getText() != null && item.getText().startsWith("Ngừng sử dụng"))
                    .findFirst().orElseThrow().isDisable()), "An OPEN table must not be deactivated from the UI");
            assertTrue(fx(() -> occupiedActions.getItems().stream()
                    .filter(item -> item.getText() != null && item.getText().startsWith("Xóa"))
                    .findFirst().orElseThrow().isDisable()), "An OPEN table must not be deleted from the UI");

            deleteTableOrder(fixtureOrderId);
            fixtureOrderId = null;
            fx(() -> ((Button) currentTableBoard(activeApp).lookup("#refreshButton")).fire());
            awaitFxCondition(() -> currentTableBoard(activeApp).lookup("#restaurant-table-" + created.id()) != null
                    && currentTableBoard(activeApp).lookup("#restaurant-table-" + created.id()).getStyleClass()
                    .contains("table-card-available"), "Removing the OPEN fixture did not refresh service status");

            runConfirmedTableAction(activeApp, created.id(), "Ngừng sử dụng", "Xác nhận ngừng sử dụng bàn",
                    "Quản lý bàn");
            assertFalse(awaitTableActivity(tableDao, created.id(), false).active());
            awaitFxCondition(() -> currentTableBoard(activeApp).lookup("#restaurant-table-" + created.id()) != null
                    && currentTableBoard(activeApp).lookup("#restaurant-table-" + created.id()).getStyleClass()
                    .contains("table-card-inactive"), "The inactive state was not refreshed in the board");

            runConfirmedTableAction(activeApp, created.id(), "Kích hoạt lại", "Xác nhận kích hoạt lại bàn",
                    "Quản lý bàn");
            assertTrue(awaitTableActivity(tableDao, created.id(), true).active());
            awaitFxCondition(() -> currentTableBoard(activeApp).lookup("#restaurant-table-" + created.id()) != null
                    && currentTableBoard(activeApp).lookup("#restaurant-table-" + created.id()).getStyleClass()
                    .contains("table-card-available"), "The active state was not refreshed in the board");

            fixtureOrderId = insertTableOrder(created.id(), adminId, "CANCELLED");
            runConfirmedTableAction(activeApp, created.id(), "Xóa bàn", "Xác nhận xóa bàn",
                    "Không thể cập nhật bàn");
            assertEquals(created.id(), awaitTableById(tableDao, created.id()).id(),
                    "A historical order must prevent the UI from deleting its table");

            deleteTableOrder(fixtureOrderId);
            fixtureOrderId = null;
            fx(() -> ((Button) currentTableBoard(activeApp).lookup("#refreshButton")).fire());
            awaitFxCondition(() -> currentTableBoard(activeApp).lookup("#table-actions-" + created.id()) != null,
                    "The board did not refresh after removing the isolated history fixture");
            runConfirmedTableAction(activeApp, created.id(), "Xóa bàn", "Xác nhận xóa bàn", "Quản lý bàn");
            assertTrue(awaitTableByIdOptional(tableDao, created.id()).isEmpty());
            awaitFxCondition(() -> Integer.toString(initialTableCount).equals(
                    text(currentTableBoard(activeApp), "#totalCountLabel")),
                    "The total table count did not return to its baseline after delete");
        } finally {
            if (app != null) closeApplication(app);
            if (fixtureOrderId != null && tableId != null) deleteTableOrder(fixtureOrderId);
            cleanupTableFixture(fixtureName, editedName);
            sessions.end();
        }
    }

    private static ApplicationFixture loadAdminApplication(UserAccountDao accounts, SessionManager sessions,
                                                             PasswordHasher passwords,
                                                             AuthenticationService authentication) throws Exception {
        return fx(() -> {
            Stage stage = new Stage();
            AppNavigator navigator = new AppNavigator(stage);
            CategoryDao categoryDao = new CategoryDao();
            AccountManagementService accountService = new AccountManagementService(accounts, sessions, passwords);
            CategoryService categoryService = new CategoryService(categoryDao, accounts, sessions);
            FoodService foodService = new FoodService(new FoodDao(), categoryDao, new PromotionDao(), accounts, sessions);
            RestaurantTableService tableService = new RestaurantTableService(new RestaurantTableDao(), accounts, sessions);
            PromotionService promotionService = new PromotionService(new PromotionDao(), accounts, sessions);
            navigator.setControllerFactory(new AppControllerFactory(authentication, accountService, categoryService,
                    foodService, promotionService, tableService, sessions, navigator));
            navigator.showApplication();
            Parent shell = stage.getScene().getRoot();
            layoutAt(shell, stage.getScene().getWidth(), stage.getScene().getHeight());
            return new ApplicationFixture(stage, shell, navigator);
        });
    }

    private static Parent currentTableBoard(ApplicationFixture app) {
        VBox contentArea = (VBox) app.shell().lookup("#contentArea");
        if (contentArea.getChildren().isEmpty()) throw new IllegalStateException("The application content is empty.");
        return (Parent) contentArea.getChildren().getFirst();
    }

    private static void closeApplication(ApplicationFixture app) throws Exception {
        fx(() -> {
            if (app.stage().getScene() != null) app.stage().getScene().setRoot(new StackPane());
            app.stage().close();
            return null;
        });
    }

    private static Stage awaitDialog(String title) throws Exception {
        awaitFxCondition(() -> findShowingDialog(title) != null, "Dialog did not open: " + title);
        return fx(() -> findShowingDialog(title));
    }

    private static RestaurantTable awaitTableByName(RestaurantTableDao dao, String name) throws Exception {
        return dao.findAll().stream().filter(table -> name.equals(table.name())).findFirst()
                .orElseGet(() -> fail("MySQL table fixture was not persisted: " + name));
    }

    private static RestaurantTable awaitTableById(RestaurantTableDao dao, long id) throws Exception {
        return dao.findById(id).orElseGet(() -> fail("MySQL table fixture was not found: " + id));
    }

    private static RestaurantTable awaitTableActivity(RestaurantTableDao dao, long id, boolean active)
            throws Exception {
        RestaurantTable table = awaitTableById(dao, id);
        assertEquals(active, table.active(), "MySQL table did not reach expected active state: " + id);
        return table;
    }

    private static Optional<RestaurantTable> awaitTableByIdOptional(RestaurantTableDao dao, long id)
            throws Exception {
        return dao.findById(id);
    }

    private static void runConfirmedTableAction(ApplicationFixture app, long id, String itemText,
                                                String confirmationTitle, String resultTitle) throws Exception {
        List<CountDownLatch> clicks = fx(() -> {
            MenuButton actions = (MenuButton) currentTableBoard(app).lookup("#table-actions-" + id);
            MenuItem action = actions.getItems().stream()
                    .filter(item -> item.getText() != null && item.getText().startsWith(itemText))
                    .findFirst().orElseThrow();
            CountDownLatch confirmationClosed = scheduleDialogButtonClick(confirmationTitle, "OK");
            CountDownLatch resultClosed = scheduleDialogButtonClick(resultTitle, "OK");
            action.fire();
            return List.of(confirmationClosed, resultClosed);
        });
        assertTrue(clicks.get(0).await(10, TimeUnit.SECONDS),
                "Confirmation dialog did not close: " + confirmationTitle);
        assertTrue(clicks.get(1).await(10, TimeUnit.SECONDS), "Result dialog did not close: " + resultTitle);
        awaitUiTaskQueue();
    }

    private static CountDownLatch scheduleDialogButtonClick(String title, String buttonText) {
        CountDownLatch clicked = new CountDownLatch(1);
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        Runnable[] poll = new Runnable[1];
        poll[0] = () -> {
            Stage target = findShowingDialog(title);
            if (target != null && target.getScene() != null) {
                Button button = target.getScene().getRoot().lookupAll(".button").stream()
                        .filter(Button.class::isInstance)
                        .map(Button.class::cast)
                        .filter(candidate -> buttonText.equals(candidate.getText()))
                        .findFirst().orElse(null);
                if (button != null) {
                    button.fire();
                    clicked.countDown();
                    return;
                }
            }
            if (System.nanoTime() < deadline) {
                PauseTransition pause = new PauseTransition(Duration.millis(30));
                pause.setOnFinished(event -> poll[0].run());
                pause.play();
            }
        };
        Platform.runLater(poll[0]);
        return clicked;
    }

    private static void awaitDialogButtonClick(CountDownLatch clicked, String description) throws Exception {
        assertTrue(clicked.await(10, TimeUnit.SECONDS), "Expected dialog action did not complete: " + description);
    }

    private static void awaitUiTaskQueue() throws Exception {
        CountDownLatch completed = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        UiTaskRunner.run(() -> { }, completed::countDown, exception -> {
            failure.set(exception);
            completed.countDown();
        });
        assertTrue(completed.await(10, TimeUnit.SECONDS), "JavaFX database task queue did not drain");
        if (failure.get() != null) throw new AssertionError("JavaFX database task queue failed", failure.get());
    }

    private static long insertTableOrder(long tableId, long createdBy, String status) throws SQLException {
        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO orders(table_id, created_by, status, opened_at, closed_at) " +
                            "VALUES(?, ?, ?, CURRENT_TIMESTAMP, CASE WHEN ? = 'OPEN' THEN NULL " +
                            "ELSE CURRENT_TIMESTAMP END)", Statement.RETURN_GENERATED_KEYS)) {
                statement.setLong(1, tableId);
                statement.setLong(2, createdBy);
                statement.setString(3, status);
                statement.setString(4, status);
                statement.executeUpdate();
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (!keys.next()) throw new SQLException("MySQL did not return the fixture order ID.");
                    long id = keys.getLong(1);
                    connection.commit();
                    return id;
                }
            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    exception.addSuppressed(rollbackFailure);
                }
                throw exception;
            }
        }
    }

    private static void deleteTableOrder(long orderId) throws SQLException {
        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try {
                deleteFixtureById(connection, "DELETE FROM invoices WHERE order_id = ?", orderId);
                deleteFixtureById(connection, "DELETE FROM order_details WHERE order_id = ?", orderId);
                deleteFixtureById(connection, "DELETE FROM orders WHERE id = ?", orderId);
                connection.commit();
            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    exception.addSuppressed(rollbackFailure);
                }
                throw exception;
            }
        }
    }

    private static void cleanupTableFixture(String originalName, String editedName) throws SQLException {
        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try {
                List<Long> ids = new ArrayList<>();
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT id FROM restaurant_tables WHERE table_name IN (?, ?)")) {
                    statement.setString(1, originalName);
                    statement.setString(2, editedName);
                    try (ResultSet result = statement.executeQuery()) {
                        while (result.next()) ids.add(result.getLong(1));
                    }
                }
                for (long id : ids) {
                    try (PreparedStatement statement = connection.prepareStatement(
                            "DELETE FROM invoices WHERE order_id IN (SELECT id FROM orders WHERE table_id = ?)")) {
                        statement.setLong(1, id);
                        statement.executeUpdate();
                    }
                    try (PreparedStatement statement = connection.prepareStatement(
                            "DELETE FROM order_details WHERE order_id IN (SELECT id FROM orders WHERE table_id = ?)")) {
                        statement.setLong(1, id);
                        statement.executeUpdate();
                    }
                    deleteFixtureById(connection, "DELETE FROM orders WHERE table_id = ?", id);
                    deleteFixtureById(connection, "DELETE FROM restaurant_tables WHERE id = ?", id);
                }
                connection.commit();
            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    exception.addSuppressed(rollbackFailure);
                }
                throw exception;
            }
        }
    }

    private static void deleteFixtureById(Connection connection, String sql, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.executeUpdate();
        }
    }

    private static void startJavaFxToolkit() throws Exception {
        CountDownLatch toolkitReady = new CountDownLatch(1);
        try {
            Platform.startup(() -> {
                Platform.setImplicitExit(false);
                toolkitReady.countDown();
            });
        } catch (IllegalStateException alreadyStarted) {
            Platform.runLater(() -> {
                Platform.setImplicitExit(false);
                toolkitReady.countDown();
            });
        }
        assertTrue(toolkitReady.await(10, TimeUnit.SECONDS), "JavaFX toolkit did not start");
    }

    private static TableBoardFixture loadTableBoard(RoleCode role, FakeRestaurantTableRepository repository)
            throws Exception {
        return fx(() -> {
            SessionManager sessions = new SessionManager();
            sessions.start(new UserSession(1, "view_test", "Nhân viên kiểm thử", role));
            RestaurantTableService service = new RestaurantTableService(repository,
                    new FakeAccountRepository(role), sessions);
            Stage stage = new Stage();
            AppNavigator navigator = new AppNavigator(stage);
            FXMLLoader loader = new FXMLLoader(FxmlSmokeIntegrationTest.class.getResource("/fxml/restaurant-tables.fxml"));
            loader.setControllerFactory(type -> {
                if (type == RestaurantTablesController.class) {
                    return new RestaurantTablesController(service, sessions, navigator);
                }
                throw new IllegalArgumentException("Unexpected controller in table view test: " + type.getName());
            });
            Parent root = loader.load();
            root.getStylesheets().add(FxmlSmokeIntegrationTest.class.getResource("/css/app.css").toExternalForm());
            stage.setScene(new Scene(root, 1280, 800));
            stage.show();
            layoutAt(root, 1280, 800);
            return new TableBoardFixture(stage, root, repository);
        });
    }

    private static TableFormFixture loadTableForm(RestaurantTableService service, SessionManager sessions,
                                                   String title,
                                                   Consumer<RestaurantTableFormController> configure)
            throws Exception {
        return fx(() -> {
            Stage stage = new Stage();
            AppNavigator navigator = new AppNavigator(stage);
            FXMLLoader loader = new FXMLLoader(FxmlSmokeIntegrationTest.class.getResource(
                    "/fxml/restaurant-table-form.fxml"));
            loader.setControllerFactory(type -> {
                if (type == RestaurantTableFormController.class) {
                    return new RestaurantTableFormController(service, sessions, navigator);
                }
                throw new IllegalArgumentException("Unexpected controller in table form: " + type.getName());
            });
            Parent root = loader.load();
            root.getStylesheets().add(FxmlSmokeIntegrationTest.class.getResource("/css/app.css").toExternalForm());
            RestaurantTableFormController controller = loader.getController();
            configure.accept(controller);
            stage.setTitle(title);
            stage.setScene(new Scene(root));
            stage.show();
            root.applyCss();
            stage.sizeToScene();
            layoutAt(root, stage.getScene().getWidth(), stage.getScene().getHeight());
            return new TableFormFixture(stage, root);
        });
    }

    private static void closeTableBoard(TableBoardFixture fixture) throws Exception {
        fx(() -> {
            if (fixture.stage().getScene() != null) fixture.stage().getScene().setRoot(new StackPane());
            fixture.stage().close();
            return null;
        });
    }

    private static void closeTableForm(TableFormFixture fixture) throws Exception {
        fx(() -> {
            fixture.stage().close();
            return null;
        });
    }

    private static String text(Parent root, String selector) {
        return ((Label) root.lookup(selector)).getText();
    }

    @SuppressWarnings("unchecked")
    private static ComboBox<String> statusFilter(Parent root) {
        return (ComboBox<String>) root.lookup("#statusFilter");
    }

    private static void awaitFxCondition(Callable<Boolean> condition, String failureMessage) throws Exception {
        if (fx(condition)) return;
        CountDownLatch completed = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        AtomicReference<Boolean> matched = new AtomicReference<>(false);
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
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
        assertTrue(completed.await(8, TimeUnit.SECONDS), failureMessage + " (JavaFX pulse wait expired)");
        if (failure.get() instanceof Exception exception) throw exception;
        if (failure.get() instanceof Error error) throw error;
        if (failure.get() != null) throw new RuntimeException(failure.get());
        assertTrue(matched.get(), failureMessage);
    }

    private static <T> T fx(Callable<T> operation) throws Exception {
        if (Platform.isFxApplicationThread()) return operation.call();
        CountDownLatch complete = new CountDownLatch(1);
        AtomicReference<T> value = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                value.set(operation.call());
            } catch (Throwable exception) {
                failure.set(exception);
            } finally {
                complete.countDown();
            }
        });
        assertTrue(complete.await(10, TimeUnit.SECONDS), "JavaFX task did not finish");
        if (failure.get() != null) {
            if (failure.get() instanceof Exception exception) throw exception;
            if (failure.get() instanceof Error error) throw error;
            throw new RuntimeException(failure.get());
        }
        return value.get();
    }

    private static void fx(Runnable operation) throws Exception {
        fx(() -> {
            operation.run();
            return null;
        });
    }

    private static void verifyStaleTableRefreshIsIgnored(List<RestaurantTable> initialRows) throws Exception {
        List<RestaurantTable> newerRows = List.of(
                new RestaurantTable(301, "Bàn Mới 1", 2, null, true, false, null),
                new RestaurantTable(302, "Bàn Mới 2", 5, null, true, true, null));
        FakeRestaurantTableRepository repository = FakeRestaurantTableRepository.withBlockedFirstRead(
                initialRows, newerRows);
        TableBoardFixture fixture = loadTableBoard(RoleCode.ADMIN, repository);
        try {
            assertTrue(repository.firstReadStarted().await(5, TimeUnit.SECONDS),
                    "The initial background read did not start");
            fx(() -> ((Button) fixture.root().lookup("#refreshButton")).fire());
            repository.releaseFirstRead().countDown();
            awaitFxCondition(() -> "2".equals(text(fixture.root(), "#totalCountLabel")),
                    "An older refresh result replaced the latest data");
            assertNotNull(fx(() -> fixture.root().lookup("#restaurant-table-302")));
            assertNull(fx(() -> fixture.root().lookup("#restaurant-table-101")));
        } finally {
            repository.releaseFirstRead().countDown();
            closeTableBoard(fixture);
        }
    }

    private record ApplicationFixture(Stage stage, Parent shell, AppNavigator navigator) { }
    private record TableBoardFixture(Stage stage, Parent root, FakeRestaurantTableRepository repository) { }
    private record TableFormFixture(Stage stage, Parent root) { }

    private static final class FakeAccountRepository implements AccountRepository {
        private final RoleCode role;

        private FakeAccountRepository(RoleCode role) { this.role = role; }

        @Override public Optional<UserAccountDetails> findByUsername(String username) { return account(); }
        @Override public Optional<UserAccountDetails> findById(long id) { return id == 1 ? account() : Optional.empty(); }
        private Optional<UserAccountDetails> account() {
            return Optional.of(new UserAccountDetails(
                    new UserAccount(1, 1, "view_test", "hash", "Nhân viên kiểm thử", true, null),
                    new Role(1, role.name(), role == RoleCode.ADMIN ? "Quản trị viên" : "Nhân viên")));
        }
        @Override public List<AccountSummary> search(String text, String roleCode, Boolean active) { return List.of(); }
        @Override public List<Role> findRoles() { return List.of(); }
        @Override public boolean usernameExists(String username, Long exceptId) { return false; }
        @Override public void create(String username, String passwordHash, String fullName, long roleId) { throw new UnsupportedOperationException(); }
        @Override public void updateProfile(long id, String fullName, long roleId, long actorId) { throw new UnsupportedOperationException(); }
        @Override public boolean replacePassword(long id, String expectedHash, String newHash) { throw new UnsupportedOperationException(); }
        @Override public void resetPassword(long id, String passwordHash) { throw new UnsupportedOperationException(); }
        @Override public boolean setActive(long id, boolean active, long actorId) { throw new UnsupportedOperationException(); }
    }

    private static final class FakeRestaurantTableRepository implements RestaurantTableRepository {
        private volatile List<RestaurantTable> rows;
        private final AtomicInteger calls = new AtomicInteger();
        private final AtomicLong nextTableId = new AtomicLong(1000);
        private volatile SQLException nextFailure;
        private volatile CountDownLatch createStarted;
        private volatile CountDownLatch allowCreate;
        private final CountDownLatch firstReadStarted;
        private final CountDownLatch allowFirstRead;
        private final List<RestaurantTable> firstResponse;
        private final List<RestaurantTable> secondResponse;

        private FakeRestaurantTableRepository(List<RestaurantTable> rows) {
            this(rows, null, null, null, null);
        }

        private FakeRestaurantTableRepository(List<RestaurantTable> rows, CountDownLatch firstReadStarted,
                                              CountDownLatch allowFirstRead, List<RestaurantTable> firstResponse,
                                              List<RestaurantTable> secondResponse) {
            this.rows = List.copyOf(rows);
            this.firstReadStarted = firstReadStarted;
            this.allowFirstRead = allowFirstRead;
            this.firstResponse = firstResponse;
            this.secondResponse = secondResponse;
        }

        private static FakeRestaurantTableRepository withBlockedFirstRead(List<RestaurantTable> first,
                                                                          List<RestaurantTable> second) {
            return new FakeRestaurantTableRepository(first, new CountDownLatch(1), new CountDownLatch(1),
                    List.copyOf(first), List.copyOf(second));
        }

        private CountDownLatch firstReadStarted() { return firstReadStarted; }
        private CountDownLatch releaseFirstRead() { return allowFirstRead; }
        private void setRows(List<RestaurantTable> newRows) { rows = List.copyOf(newRows); }
        private void failNext(SQLException exception) { nextFailure = exception; }
        private void blockNextCreate() {
            createStarted = new CountDownLatch(1);
            allowCreate = new CountDownLatch(1);
        }
        private CountDownLatch createStarted() { return createStarted; }
        private CountDownLatch releaseCreate() { return allowCreate; }

        @Override public List<RestaurantTable> findAll() throws SQLException {
            int call = calls.incrementAndGet();
            if (firstReadStarted != null && call == 1) {
                firstReadStarted.countDown();
                try {
                    if (!allowFirstRead.await(8, TimeUnit.SECONDS)) throw new SQLException("Fixture read timed out");
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    throw new SQLException("Fixture read interrupted", exception);
                }
                return firstResponse;
            }
            if (firstReadStarted != null && call == 2) return secondResponse;
            SQLException failure = nextFailure;
            nextFailure = null;
            if (failure != null) throw failure;
            return rows;
        }
        @Override public Optional<RestaurantTable> findById(long id) {
            return rows.stream().filter(row -> row.id() == id).findFirst();
        }
        @Override public List<RestaurantTable> search(String name, RestaurantTableStatus status) { return rows; }
        @Override public boolean hasOpenOrder(long tableId) {
            return findById(tableId).map(RestaurantTable::hasOpenOrder).orElse(false);
        }
        @Override public boolean hasOrderHistory(long tableId) { return false; }
        @Override public boolean nameExists(String name, Long exceptId) {
            return rows.stream().anyMatch(row -> (exceptId == null || row.id() != exceptId)
                    && row.name().equalsIgnoreCase(name));
        }
        @Override public List<RestaurantTable> findStatusInconsistencies() { return rows.stream().filter(RestaurantTable::hasInactiveOpenOrder).toList(); }
        @Override public long create(String name, int capacity, String note) throws SQLException {
            CountDownLatch started = createStarted;
            CountDownLatch release = allowCreate;
            if (started != null && release != null) {
                started.countDown();
                try {
                    if (!release.await(5, TimeUnit.SECONDS)) throw new SQLException("Create fixture timed out");
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    throw new SQLException("Create fixture interrupted", exception);
                } finally {
                    createStarted = null;
                    allowCreate = null;
                }
            }
            long id = nextTableId.incrementAndGet();
            synchronized (this) {
                List<RestaurantTable> updated = new ArrayList<>(rows);
                updated.add(new RestaurantTable(id, name, capacity, note, true, false, null));
                rows = List.copyOf(updated);
            }
            return id;
        }
        @Override public RestaurantTableUpdateResult updateDetails(long id, String name, int capacity, String note) {
            synchronized (this) {
                List<RestaurantTable> updated = new ArrayList<>(rows);
                for (int index = 0; index < updated.size(); index++) {
                    RestaurantTable row = updated.get(index);
                    if (row.id() == id) {
                        if (row.hasInactiveOpenOrder()) return RestaurantTableUpdateResult.INACTIVE_WITH_OPEN_ORDER;
                        updated.set(index, new RestaurantTable(id, name, capacity, note, row.active(),
                                row.occupied(), row.createdAt()));
                        rows = List.copyOf(updated);
                        return RestaurantTableUpdateResult.UPDATED;
                    }
                }
                return RestaurantTableUpdateResult.NOT_FOUND;
            }
        }
        @Override public RestaurantTableStateChangeResult deactivate(long id) {
            return setActive(id, false);
        }
        @Override public RestaurantTableStateChangeResult activate(long id) {
            return setActive(id, true);
        }
        private RestaurantTableStateChangeResult setActive(long id, boolean active) {
            synchronized (this) {
                List<RestaurantTable> updated = new ArrayList<>(rows);
                for (int index = 0; index < updated.size(); index++) {
                    RestaurantTable row = updated.get(index);
                    if (row.id() != id) continue;
                    if (!row.active() && row.hasOpenOrder()) {
                        return RestaurantTableStateChangeResult.INACTIVE_WITH_OPEN_ORDER;
                    }
                    if (!active && row.hasOpenOrder()) return RestaurantTableStateChangeResult.HAS_OPEN_ORDER;
                    if (row.active() == active) return RestaurantTableStateChangeResult.ALREADY_IN_STATE;
                    updated.set(index, new RestaurantTable(id, row.name(), row.capacity(), row.note(), active,
                            row.occupied(), row.createdAt()));
                    rows = List.copyOf(updated);
                    return RestaurantTableStateChangeResult.CHANGED;
                }
                return RestaurantTableStateChangeResult.NOT_FOUND;
            }
        }
        @Override public RestaurantTableDeleteResult deleteIfUnused(long id) {
            synchronized (this) {
                RestaurantTable row = rows.stream().filter(item -> item.id() == id).findFirst().orElse(null);
                if (row == null) return RestaurantTableDeleteResult.NOT_FOUND;
                if (row.hasOpenOrder()) return row.active() ? RestaurantTableDeleteResult.HAS_OPEN_ORDER
                        : RestaurantTableDeleteResult.INACTIVE_WITH_OPEN_ORDER;
                List<RestaurantTable> updated = rows.stream().filter(item -> item.id() != id).toList();
                rows = List.copyOf(updated);
                return RestaurantTableDeleteResult.DELETED;
            }
        }
    }

    private static void continueAfterCategoryLoad(Stage stage, AppNavigator navigator, Parent shell,
                                                  VBox contentArea, Parent categories,
                                                  UiFixture fixture,
                                                  SessionManager sessions, AuthenticationService authentication,
                                                  AtomicReference<Throwable> failure,
                                                  CountDownLatch reviewComplete) {
        try {
            for (int[] size : new int[][]{{1000, 600}, {1280, 800}, {1366, 768}, {1600, 900}, {1920, 1080}}) {
                stage.setWidth(size[0]);
                stage.setHeight(size[1]);
                layoutAt(shell, size[0], size[1]);
                assertWithinScene(categories.lookup("#addButton"), size[0], size[1],
                        "Category add button at " + size[0]);
                assertWithinScene(categories.lookup("#categoryTable"), size[0], size[1],
                        "Category table at " + size[0]);
                saveSnapshot(shell, "categories-" + size[0] + "x" + size[1] + ".png");
            }
            reviewRestaurantTablesRoute(stage, navigator, shell, contentArea, fixture, sessions, authentication,
                    failure, reviewComplete);
        } catch (Throwable exception) {
            failure.compareAndSet(null, exception);
            completeReview(reviewComplete);
        }
    }

    private static void reviewRestaurantTablesRoute(Stage stage, AppNavigator navigator, Parent shell,
                                                     VBox contentArea, UiFixture fixture, SessionManager sessions,
                                                     AuthenticationService authentication,
                                                     AtomicReference<Throwable> failure,
                                                     CountDownLatch reviewComplete) {
        try {
            ToggleButton tablesNavigation = (ToggleButton) shell.lookup("#tablesNavButton");
            assertTrue(tablesNavigation.isVisible(), "ADMIN must see table management navigation");
            tablesNavigation.fire();
            assertTrue(tablesNavigation.isSelected(), "The table navigation item should be active on this route");
            assertEquals("Bàn phục vụ", ((Label) shell.lookup("#sectionTitle")).getText());
            layoutAt(shell, stage.getScene().getWidth(), stage.getScene().getHeight());
            Parent tables = (Parent) contentArea.getChildren().getFirst();
            assertNotNull(tables.lookup("#tableTiles"), "Unexpected table route root: "
                    + tables.getClass().getSimpleName() + ", style classes=" + tables.getStyleClass()
                    + ", child count=" + tables.getChildrenUnmodifiable().size());
            assertNotNull(tables.lookup("#statusFilter"), "The table status filter should be in the loaded FXML");
            assertTrue(((Button) tables.lookup("#addButton")).isVisible(), "ADMIN should see the add action");
            Label count = (Label) tables.lookup("#resultLabel");
            pollForFoodResult(count, () -> count.getText().startsWith("Hiển thị "), failure, reviewComplete, () -> {
                try {
                    for (int[] size : new int[][]{{1000, 600}, {1280, 800}}) {
                        stage.setWidth(size[0]);
                        stage.setHeight(size[1]);
                        layoutAt(shell, size[0], size[1]);
                        assertWithinScene(tables.lookup("#searchField"), size[0], size[1],
                                "Table search at " + size[0]);
                        assertWithinScene(tables.lookup("#table-overview"), size[0], size[1],
                                "Table overview at " + size[0]);
                        assertWithinScene(tables.lookup("#resultsHost"), size[0], size[1],
                                "Table grid at " + size[0]);
                        saveSnapshot(shell, size[0] == 1280 ? "restaurant-tables.png"
                                : "restaurant-tables-1000x600.png");
                    }

                    navigator.openModal("/fxml/restaurant-table-form.fxml", "Thêm bàn", 500,
                            RestaurantTableFormController.class,
                            controller -> controller.configureCreate(() -> { }));
                    Stage createDialog = findShowingDialog("Thêm bàn");
                    assertNotNull(createDialog, "ADMIN should be able to open the add-table form");
                    assertTrue(((TextField) createDialog.getScene().getRoot().lookup("#nameField")).getText().isEmpty());
                    assertWithinScene(createDialog.getScene().getRoot().lookup("#saveButton"),
                            createDialog.getScene().getWidth(), createDialog.getScene().getHeight(),
                            "Table create form");
                    saveSnapshot(createDialog.getScene().getRoot(), "restaurant-table-form-create.png");
                    createDialog.close();

                    TilePane cards = (TilePane) tables.lookup("#tableTiles");
                    Parent firstCard = (Parent) cards.getChildren().getFirst();
                    MenuButton actions = (MenuButton) firstCard.lookup(".table-actions-menu");
                    assertNotNull(actions, "ADMIN table cards should expose the action menu");
                    MenuItem editAction = actions.getItems().stream()
                            .filter(item -> "Chỉnh sửa thông tin".equals(item.getText())).findFirst().orElseThrow();
                    editAction.fire();
                    Stage editDialog = findShowingDialog("Chỉnh sửa bàn");
                    assertNotNull(editDialog, "ADMIN should be able to open the edit-table form");
                    assertFalse(((TextField) editDialog.getScene().getRoot().lookup("#nameField")).getText().isBlank(),
                            "The edit form should contain the selected table's current name");
                    saveSnapshot(editDialog.getScene().getRoot(), "restaurant-table-form-edit.png");
                    editDialog.close();

                    TextField search = (TextField) tables.lookup("#searchField");
                    search.setText("UI_SMOKE_NO_TABLE_" + System.nanoTime());
                    assertTrue(((VBox) tables.lookup("#emptyStateBox")).isVisible(),
                            "Search with no matches should show its empty state");
                    search.clear();

                    ((ToggleButton) shell.lookup("#homeNavButton")).fire();
                    ((ToggleButton) shell.lookup("#foodsNavButton")).fire();
                    Parent foods = (Parent) contentArea.getChildren().getFirst();
                    Label foodCount = (Label) foods.lookup("#resultLabel");
                    TableView<?> foodTable = (TableView<?>) foods.lookup("#foodTable");
                    pollForFoodResult(foodCount,
                            () -> (fixture.expectedFoodCount() + " món ăn").equals(foodCount.getText())
                                    && foodTable.getItems().size() == fixture.expectedFoodCount(),
                            failure, reviewComplete, () -> reviewFoodScreen(stage, navigator, shell, contentArea,
                                    foods, fixture, sessions, authentication, failure, reviewComplete));
                } catch (Throwable exception) {
                    failure.compareAndSet(null, exception);
                    completeReview(reviewComplete);
                }
            });
        } catch (Throwable exception) {
            failure.compareAndSet(null, exception);
            completeReview(reviewComplete);
        }
    }

    private static void reviewFoodScreen(Stage stage, AppNavigator navigator, Parent shell, VBox contentArea,
                                         Parent foods, UiFixture fixture, SessionManager sessions,
                                         AuthenticationService authentication,
                                         AtomicReference<Throwable> failure, CountDownLatch reviewComplete) {
        try {
            Label result = (Label) foods.lookup("#resultLabel");
            TableView<?> table = (TableView<?>) foods.lookup("#foodTable");
            TextField search = (TextField) foods.lookup("#searchField");
            ComboBox<?> categoryFilter = (ComboBox<?>) foods.lookup("#categoryFilter");
            ComboBox<?> statusFilter = (ComboBox<?>) foods.lookup("#statusFilter");
            for (int[] size : new int[][]{{1000, 600}, {1280, 800}, {1366, 768}, {1600, 900}, {1920, 1080}}) {
                stage.setWidth(size[0]);
                stage.setHeight(size[1]);
                layoutAt(shell, size[0], size[1]);
                assertWithinScene(foods.lookup("#addButton"), size[0], size[1], "Food add button at " + size[0]);
                assertWithinScene(foods.lookup("#foodTable"), size[0], size[1], "Food table at " + size[0]);
                saveSnapshot(shell, "foods-" + size[0] + "x" + size[1] + ".png");
            }
            assertEquals(fixture.foodFilterCategoryChoices(),
                    categoryFilter.getItems().stream().map(Object::toString).toList(),
                    "The food category filter should show the database categories and its all option");
            assertEquals(java.util.List.of("Tất cả", "Đang bán", "Ngừng bán"), statusFilter.getItems());
            int demoCategoryIndex = fixture.foodFilterCategoryChoices().indexOf(fixture.demoCategoryChoice());
            assertTrue(demoCategoryIndex > 0, "A demo category should be available for the category filter check");
            int selectedDemoCategoryIndex = demoCategoryIndex;

            search.setText("UI_SMOKE_NO_MATCH_" + System.nanoTime());
            pollForFoodResult(result, () -> "0 món ăn".equals(result.getText()), failure, reviewComplete, () -> {
                search.clear();
                categoryFilter.getSelectionModel().select(selectedDemoCategoryIndex);
                pollForFoodResult(result, () -> result.getText().endsWith(" món ăn")
                                && table.getItems().size() < fixture.expectedFoodCount()
                                && !table.getItems().isEmpty()
                                && table.getItems().stream().map(Food.class::cast)
                                        .allMatch(food -> food.categoryId() == fixture.demoCategoryId()),
                        failure, reviewComplete, () -> {
                            statusFilter.getSelectionModel().select(1);
                            pollForFoodResult(result, () -> result.getText().endsWith(" món ăn")
                                            && result.getText().equals(table.getItems().size() + " món ăn")
                                            && !table.getItems().isEmpty()
                                            && table.getItems().stream().map(Food.class::cast)
                                                    .allMatch(food -> food.available()
                                                            && food.categoryId() == fixture.demoCategoryId()),
                                    failure, reviewComplete, () -> {
                                        categoryFilter.getSelectionModel().selectFirst();
                                        statusFilter.getSelectionModel().select(2);
                                        pollForFoodResult(result, () -> result.getText().equals(
                                                        table.getItems().size() + " món ăn")
                                                        && table.getItems().stream().map(Food.class::cast)
                                                                .allMatch(food -> !food.available())
                                                        && table.getItems().stream().map(Food.class::cast)
                                                                .anyMatch(food -> food.id() == fixture.foodId()),
                                                failure, reviewComplete, () -> {
                                                    categoryFilter.getSelectionModel().selectFirst();
                                                    statusFilter.getSelectionModel().selectFirst();
                                                    pollForFoodResult(result, () -> (fixture.expectedFoodCount() + " món ăn")
                                                                    .equals(result.getText())
                                                                    && table.getItems().size() == fixture.expectedFoodCount(),
                                                            failure, reviewComplete, () -> reviewFoodForms(stage, navigator,
                                                                    shell, contentArea, foods, fixture, sessions, authentication,
                                                                    failure, reviewComplete));
                                                });
                                    });
                        });
            });
        } catch (Throwable exception) {
            failure.compareAndSet(null, exception);
            completeReview(reviewComplete);
        }
    }

    private static void reviewFoodForms(Stage stage, AppNavigator navigator, Parent shell, VBox contentArea,
                                        Parent foods, UiFixture fixture, SessionManager sessions,
                                        AuthenticationService authentication,
                                        AtomicReference<Throwable> failure, CountDownLatch reviewComplete) {
        try {
            stage.setWidth(1000);
            stage.setHeight(600);
            layoutAt(shell, 1000, 600);
            navigator.openModal("/fxml/food-form.fxml", "Thêm món ăn", 540,
                    FoodFormController.class, controller -> controller.configureCreate(() -> { }));
            Stage createDialog = findShowingDialog("Thêm món ăn");
            assertNotNull(createDialog, "Food create form should be created by ControllerFactory");
            Button saveButton = (Button) createDialog.getScene().getRoot().lookup("#saveButton");
            Button cancelButton = (Button) createDialog.getScene().getRoot().lookup("#cancelButton");
            assertTrue(saveButton.isDisabled(), "Saving should remain disabled while category and promotion choices load");
            assertFalse(cancelButton.isDisabled(), "The form should remain cancellable while read-only choices load");
            verifyFoodOptions(createDialog, true, fixture, failure,
                    () -> continueAfterFoodCreate(stage, navigator, shell, contentArea, foods, fixture, sessions,
                            authentication, failure, reviewComplete),
                    () -> completeReview(reviewComplete));
        } catch (Throwable exception) {
            failure.compareAndSet(null, exception);
            completeReview(reviewComplete);
        }
    }

    private static void verifyFoodOptions(Stage dialog, boolean create, UiFixture fixture,
                                         AtomicReference<Throwable> failure,
                                         Runnable onLoaded, Runnable onFailure) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
        PauseTransition poll = new PauseTransition(Duration.millis(100));
        poll.setOnFinished(event -> {
            try {
                ComboBox<?> categories = (ComboBox<?>) dialog.getScene().getRoot().lookup("#categoryCombo");
                ComboBox<?> promotions = (ComboBox<?>) dialog.getScene().getRoot().lookup("#promotionCombo");
                javafx.scene.control.CheckBox available = (javafx.scene.control.CheckBox)
                        dialog.getScene().getRoot().lookup("#availableCheckBox");
                Button saveButton = (Button) dialog.getScene().getRoot().lookup("#saveButton");
                if (saveButton.isDisabled() && System.nanoTime() < deadline) {
                    poll.playFromStart();
                    return;
                }
                assertEquals(fixture.categoryChoices(),
                        categories.getItems().stream().map(Object::toString).toList(),
                        "Category choices should match the current MySQL categories");
                assertEquals(fixture.expectedPromotionChoices(create),
                        promotions.getItems().stream().map(Object::toString).toList(),
                        "Promotion choices should match usable promotions and the current expired promotion");
                assertFalse(saveButton.isDisabled(), "Save should enable when form choices have loaded");
                assertFalse(available.isDisabled(), "The selling state should be editable after options load");
                assertWithinScene(saveButton, dialog.getScene().getWidth(), dialog.getScene().getHeight(),
                        "Food form save action");
                if (create) {
                    TextField name = (TextField) dialog.getScene().getRoot().lookup("#nameField");
                    TextField price = (TextField) dialog.getScene().getRoot().lookup("#priceField");
                    TextArea description = (TextArea) dialog.getScene().getRoot().lookup("#descriptionField");
                    TextField imagePath = (TextField) dialog.getScene().getRoot().lookup("#imagePathField");
                    assertEquals(-1, ((ComboBox<?>) dialog.getScene().getRoot().lookup("#categoryCombo")).getSelectionModel().getSelectedIndex(),
                            "Create should not silently choose a category");
                    saveSnapshot(dialog.getScene().getRoot(), "food-create.png");
                    name.setText("M".repeat(121));
                    assertEquals(120, name.getText().codePointCount(0, name.getText().length()));
                    price.setText("125000.50");
                    assertEquals("125000.50", price.getText(), "Decimal input must remain exact and ungrouped");
                    description.setText("D".repeat(501));
                    imagePath.setText("i".repeat(501));
                    assertEquals(500, description.getText().codePointCount(0, description.getText().length()));
                    assertEquals(500, imagePath.getText().codePointCount(0, imagePath.getText().length()));
                } else {
                    assertTrue(categories.getValue().toString().contains("(Ngừng sử dụng)"),
                            "The current inactive category should remain selected and be labelled");
                    assertNotNull(((ComboBox<?>) dialog.getScene().getRoot().lookup("#promotionCombo")).getValue(),
                            "Existing promotion selection should remain visible");
                    assertTrue(promotions.getValue().toString().contains("(đã hết hạn)"),
                            "The current expired promotion should remain selected and be labelled");
                    saveSnapshot(dialog.getScene().getRoot(), "food-edit.png");
                }
                onLoaded.run();
            } catch (Throwable exception) {
                failure.compareAndSet(null, exception);
                onFailure.run();
            }
        });
        poll.play();
    }

    private static void continueAfterFoodCreate(Stage stage, AppNavigator navigator, Parent shell, VBox contentArea,
                                                Parent foods, UiFixture fixture, SessionManager sessions,
                                                AuthenticationService authentication,
                                                AtomicReference<Throwable> failure, CountDownLatch reviewComplete) {
        try {
            findShowingDialog("Thêm món ăn").close();
            TableView<?> foodTable = (TableView<?>) foods.lookup("#foodTable");
            Food existing = foodTable.getItems().stream().map(Food.class::cast)
                    .filter(food -> food.id() == fixture.foodId() && food.promotionId() != null)
                    .findFirst().orElseThrow();
            navigator.openModal("/fxml/food-form.fxml", "Chỉnh sửa món ăn", 540,
                    FoodFormController.class, controller -> controller.configureEdit(existing, () -> { }));
            Stage editDialog = findShowingDialog("Chỉnh sửa món ăn");
            assertNotNull(editDialog);
            assertEquals(existing.name(), ((TextField) editDialog.getScene().getRoot().lookup("#nameField")).getText());
            verifyFoodOptions(editDialog, false, fixture, failure,
                    () -> continueAfterFoodEdit(stage, navigator, shell, contentArea, sessions,
                            authentication, failure, reviewComplete),
                    () -> completeReview(reviewComplete));
        } catch (Throwable exception) {
            failure.compareAndSet(null, exception);
            completeReview(reviewComplete);
        }
    }

    private static void continueAfterFoodEdit(Stage stage, AppNavigator navigator, Parent shell, VBox contentArea,
                                              SessionManager sessions, AuthenticationService authentication,
                                              AtomicReference<Throwable> failure, CountDownLatch reviewComplete) {
        findShowingDialog("Chỉnh sửa món ăn").close();
        continueAfterFoodReview(stage, navigator, shell, contentArea, sessions, authentication, failure, reviewComplete);
    }

    private static void continueAfterFoodReview(Stage stage, AppNavigator navigator, Parent shell, VBox contentArea,
                                                SessionManager sessions, AuthenticationService authentication,
                                                AtomicReference<Throwable> failure, CountDownLatch reviewComplete) {
        try {
            ToggleButton accountsNavigation = (ToggleButton) shell.lookup("#accountsNavButton");
            accountsNavigation.fire();
            Parent accounts = (Parent) contentArea.getChildren().get(0);
            for (int[] size : new int[][]{{1280, 800}, {1366, 768}, {1600, 900}, {1920, 1080}}) {
                stage.setWidth(size[0]);
                stage.setHeight(size[1]);
                layoutAt(shell, size[0], size[1]);
                assertWithinScene(accounts.lookup("#addButton"), size[0], size[1], "Add account button at " + size[0]);
                assertWithinScene(accounts.lookup("#accountTable"), size[0], size[1], "Accounts table at " + size[0]);
                saveSnapshot(shell, "accounts-" + size[0] + "x" + size[1] + ".png");
            }

            navigator.openModal("/fxml/account-form.fxml", "Thêm tài khoản", 500,
                    AccountFormController.class, controller -> controller.configureCreate(() -> { }));
            Stage createDialog = findShowingDialog("Thêm tài khoản");
            assertNotNull(createDialog, "Create dialog should be owned and shown");
            assertTrue(createDialog.getHeight() < 720, "Create dialog should fit within the reference work area");
            assertPasswordInputsInitialized(createDialog);
            assertRoleLoading(createDialog);
            saveSnapshot(createDialog.getScene().getRoot(), "account-create-loading.png");
            verifyRoleLoad(createDialog, "STAFF", "account-create.png", failure,
                    () -> openEditDialogAndContinue(stage, navigator, sessions, authentication,
                            failure, reviewComplete),
                    () -> completeReview(reviewComplete));
        } catch (Throwable exception) {
            failure.compareAndSet(null, exception);
            completeReview(reviewComplete);
        }
    }

    private static void pollForFoodResult(Label resultLabel, java.util.function.BooleanSupplier condition,
                                          AtomicReference<Throwable> failure, CountDownLatch reviewComplete,
                                          Runnable onReady) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
        PauseTransition poll = new PauseTransition(Duration.millis(100));
        poll.setOnFinished(event -> {
            try {
                if (condition.getAsBoolean()) {
                    onReady.run();
                } else if (System.nanoTime() >= deadline) {
                    fail("Food list did not reach expected state; status=" + resultLabel.getText());
                } else {
                    poll.playFromStart();
                }
            } catch (Throwable exception) {
                failure.compareAndSet(null, exception);
                completeReview(reviewComplete);
            }
        });
        poll.play();
    }

    private static void pollForCategoryResult(Label resultLabel, java.util.function.BooleanSupplier condition,
                                              AtomicReference<Throwable> failure, CountDownLatch reviewComplete,
                                              Runnable onReady) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
        PauseTransition poll = new PauseTransition(Duration.millis(100));
        poll.setOnFinished(event -> {
            try {
                if (condition.getAsBoolean()) {
                    onReady.run();
                } else if (System.nanoTime() >= deadline) {
                    fail("Category list did not reach expected state; status=" + resultLabel.getText());
                } else {
                    poll.playFromStart();
                }
            } catch (Throwable exception) {
                failure.compareAndSet(null, exception);
                completeReview(reviewComplete);
            }
        });
        poll.play();
    }

    private static void openEditDialogAndContinue(Stage stage, AppNavigator navigator,
                                                   SessionManager sessions,
                                                   AuthenticationService authentication,
                                                   AtomicReference<Throwable> failure,
                                                   CountDownLatch reviewComplete) {
        try {
            findShowingDialog("Thêm tài khoản").close();
            navigator.openModal("/fxml/account-form.fxml", "Chỉnh sửa tài khoản", 500,
                    AccountFormController.class, controller -> controller.configureEdit(
                            new com.foodmanagement.model.AccountSummary(2, "staff_demo", "Nhân viên thử", 2,
                                    "STAFF", "Nhân viên", true, null), () -> { }));
            Stage editDialog = findShowingDialog("Chỉnh sửa tài khoản");
            assertNotNull(editDialog, "Edit dialog should be shown");
            assertRoleLoading(editDialog);
            saveSnapshot(editDialog.getScene().getRoot(), "account-edit-loading.png");
            verifyRoleLoad(editDialog, "STAFF", "account-edit.png", failure,
            () -> finishRemainingReview(stage, navigator, sessions, authentication,
                            failure, reviewComplete),
                    () -> completeReview(reviewComplete));
        } catch (Throwable exception) {
            failure.compareAndSet(null, exception);
            completeReview(reviewComplete);
        }
    }

    private static void assertRoleLoading(Stage dialog) {
        Button saveButton = (Button) dialog.getScene().getRoot().lookup("#saveButton");
        Label messageLabel = (Label) dialog.getScene().getRoot().lookup("#messageLabel");
        assertNotNull(saveButton, "Account form save button should exist");
        assertNotNull(messageLabel, "Account form status label should exist");
        assertTrue(saveButton.isDisabled(), "Saving must stay disabled while roles are loading");
        assertEquals("Đang tải vai trò…", messageLabel.getText());
    }

    private static void assertPasswordInputsInitialized(Stage dialog) {
        PasswordInput password = (PasswordInput) dialog.getScene().getRoot().lookup("#passwordInput");
        PasswordInput confirmation = (PasswordInput) dialog.getScene().getRoot().lookup("#confirmationInput");
        assertNotNull(password);
        assertNotNull(confirmation);
        assertNotNull(password.getText(), "The create form password input must be initialized");
        assertNotNull(confirmation.getText(), "The create form confirmation input must be initialized");
    }

    private static void verifyRoleLoad(Stage dialog, String expectedSelection, String snapshot,
                                      AtomicReference<Throwable> failure, Runnable onLoaded,
                                      Runnable onFailure) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        PauseTransition poll = new PauseTransition(Duration.millis(100));
        poll.setOnFinished(event -> {
            try {
                ComboBox<?> roleCombo = (ComboBox<?>) dialog.getScene().getRoot().lookup("#roleCombo");
                Button saveButton = (Button) dialog.getScene().getRoot().lookup("#saveButton");
                Label messageLabel = (Label) dialog.getScene().getRoot().lookup("#messageLabel");
                if (saveButton.isDisabled() && System.nanoTime() < deadline) {
                    poll.playFromStart();
                    return;
                }
                assertEquals(Set.of("ADMIN", "STAFF"), roleCombo.getItems().stream()
                        .map(item -> ((Role) item).code()).collect(java.util.stream.Collectors.toSet()),
                        "Account role options should load from MySQL");
                assertEquals(expectedSelection, ((Role) roleCombo.getValue()).code());
                assertFalse(saveButton.isDisabled(), "Saving should become available after roles load");
                assertEquals("", messageLabel.getText());
                saveSnapshot(dialog.getScene().getRoot(), snapshot);
                onLoaded.run();
            } catch (Throwable exception) {
                failure.compareAndSet(null, exception);
                onFailure.run();
            }
        });
        poll.play();
    }

    private static void finishRemainingReview(Stage stage, AppNavigator navigator,
                                              SessionManager sessions,
                                              AuthenticationService authentication,
                                              AtomicReference<Throwable> failure,
                                              CountDownLatch reviewComplete) {
        try {
            findShowingDialog("Chỉnh sửa tài khoản").close();
            navigator.openModal("/fxml/password-dialog.fxml", "Đổi mật khẩu", 460,
                    PasswordDialogController.class, PasswordDialogController::configureSelf);
            Stage passwordDialog = findShowingDialog("Đổi mật khẩu");
            assertNotNull(passwordDialog, "Password dialog should be shown");
            saveSnapshot(passwordDialog.getScene().getRoot(), "password-change.png");
            passwordDialog.close();

            navigator.openModal("/fxml/password-dialog.fxml", "Đặt lại mật khẩu", 460,
                    PasswordDialogController.class, controller -> controller.configureReset(
                            new com.foodmanagement.model.AccountSummary(2, "staff_demo", "Nhân viên thử", 2,
                                    "STAFF", "Nhân viên", true, null)));
            Stage resetDialog = findShowingDialog("Đặt lại mật khẩu");
            assertNotNull(resetDialog, "Password reset dialog should be shown");
            saveSnapshot(resetDialog.getScene().getRoot(), "password-reset.png");
            resetDialog.close();

            authentication.logout();
            sessions.start(new UserSession(3, "nhanvien1", "Nhân viên demo 1", RoleCode.STAFF));
            navigator.showApplication();
            Parent staffShell = stage.getScene().getRoot();
            layoutAt(staffShell, stage.getScene().getWidth(), stage.getScene().getHeight());
            ToggleButton staffAccountsNavigation = (ToggleButton) staffShell.lookup("#accountsNavButton");
            assertFalse(staffAccountsNavigation.isVisible(), "STAFF must not see account management navigation");
            ToggleButton staffCategoriesNavigation = (ToggleButton) staffShell.lookup("#categoriesNavButton");
            assertFalse(staffCategoriesNavigation.isVisible(), "STAFF must not see category management navigation");
            ToggleButton staffFoodsNavigation = (ToggleButton) staffShell.lookup("#foodsNavButton");
            assertFalse(staffFoodsNavigation.isVisible(), "STAFF must not see food management navigation");
            Parent attemptedFoodRoute = navigator.load("/fxml/foods.fxml");
            assertNotNull(attemptedFoodRoute, "The protected food route should load through the guarded factory");
            Parent authorizedStaffShell = stage.getScene().getRoot();
            assertNull(authorizedStaffShell.lookup("#foodTable"),
                    "STAFF route attempts must return to the authorized application screen");
            saveSnapshot(authorizedStaffShell, "overview-staff.png");

            ToggleButton tablesNavigation = (ToggleButton) authorizedStaffShell.lookup("#tablesNavButton");
            assertTrue(tablesNavigation.isVisible(), "STAFF must be able to open the table board");
            tablesNavigation.fire();
            VBox contentArea = (VBox) authorizedStaffShell.lookup("#contentArea");
            Parent tables = (Parent) contentArea.getChildren().getFirst();
            layoutAt(authorizedStaffShell, stage.getScene().getWidth(), stage.getScene().getHeight());
            Label result = (Label) tables.lookup("#resultLabel");
            pollForFoodResult(result, () -> result.getText().startsWith("Hiển thị "), failure,
                    reviewComplete, () -> finishStaffTableReview(stage, navigator, sessions, authorizedStaffShell,
                            contentArea, tables, failure, reviewComplete));
        } catch (Throwable exception) {
            failure.compareAndSet(null, exception);
            completeReview(reviewComplete);
        }
    }

    private static void finishStaffTableReview(Stage stage, AppNavigator navigator, SessionManager sessions,
                                                Parent shell, VBox contentArea, Parent tables,
                                                AtomicReference<Throwable> failure,
                                                CountDownLatch reviewComplete) {
        try {
            assertTrue(((ToggleButton) shell.lookup("#tablesNavButton")).isSelected());
            assertEquals("Bàn phục vụ", ((Label) shell.lookup("#sectionTitle")).getText());
            assertFalse(((Button) tables.lookup("#addButton")).isVisible());
            assertFalse(((Button) tables.lookup("#addButton")).isManaged());
            TilePane cards = (TilePane) tables.lookup("#tableTiles");
            assertFalse(cards.getChildren().isEmpty(), "STAFF review expects the existing demo table list");
            Parent firstCard = (Parent) cards.getChildren().getFirst();
            assertNull(firstCard.lookup(".table-actions-menu"), "STAFF must not see card CRUD actions");
            javafx.fxml.LoadException deniedForm = assertThrows(javafx.fxml.LoadException.class,
                    () -> navigator.openModal("/fxml/restaurant-table-form.fxml",
                    "Thêm bàn", 500, RestaurantTableFormController.class,
                    controller -> controller.configureCreate(() -> { })));
            assertTrue(hasSecurityCause(deniedForm), "STAFF form access must be rejected by the controller factory");

            stage.setWidth(1000);
            stage.setHeight(600);
            layoutAt(shell, 1000, 600);
            assertWithinScene(tables.lookup("#table-overview"), 1000, 600, "STAFF table overview");
            assertWithinScene(tables.lookup("#resultsHost"), 1000, 600, "STAFF table cards");
            saveSnapshot(shell, "restaurant-tables-staff.png");

            ((MenuButton) shell.lookup("#accountMenu")).getItems().stream()
                    .filter(item -> "Đăng xuất".equals(item.getText())).findFirst().orElseThrow().fire();
            assertFalse(sessions.isAuthenticated(), "Logout should clear the user session");
            javafx.fxml.LoadException deniedBoard = assertThrows(javafx.fxml.LoadException.class,
                    () -> navigator.load("/fxml/restaurant-tables.fxml"),
                    "An unauthenticated caller must not load the table view");
            assertTrue(hasSecurityCause(deniedBoard), "Anonymous table access must be rejected by the controller factory");
            saveSnapshot(stage.getScene().getRoot(), "logout-login.png");
        } catch (Throwable exception) {
            failure.compareAndSet(null, exception);
        } finally {
            completeReview(reviewComplete);
        }
    }

    private static void completeReview(CountDownLatch reviewComplete) {
        for (Window window : new ArrayList<>(Window.getWindows())) {
            if (window instanceof Stage openStage && openStage.isShowing()) openStage.close();
        }
        reviewComplete.countDown();
    }

    private static boolean hasSecurityCause(Throwable failure) {
        for (Throwable current = failure; current != null; current = current.getCause()) {
            if (current instanceof SecurityException) return true;
        }
        return false;
    }

    private static void layoutAt(Node root, double width, double height) {
        if (root instanceof javafx.scene.layout.Region region) region.resize(width, height);
        root.applyCss();
        if (root instanceof Parent parent) parent.layout();
    }

    private static void assertWithinScene(Node node, double width, double height, String name) {
        Bounds bounds = node.localToScene(node.getBoundsInLocal());
        assertTrue(bounds.getMinX() >= -1 && bounds.getMinY() >= -1
                        && bounds.getMaxX() <= width + 1
                        && bounds.getMaxY() <= height + 1,
                name + " should remain within the scene; bounds=" + bounds);
    }

    private static Stage findShowingDialog(String title) {
        return Window.getWindows().stream()
                .filter(Stage.class::isInstance)
                .map(Stage.class::cast)
                .filter(Stage::isShowing)
                .filter(stage -> title.equals(stage.getTitle()))
                .findFirst().orElse(null);
    }

    private static void saveSnapshot(Node node, String filename) throws IOException {
        WritableImage snapshot = node.snapshot(new SnapshotParameters(), null);
        int width = (int) Math.ceil(snapshot.getWidth());
        int height = (int) Math.ceil(snapshot.getHeight());
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        var pixelReader = snapshot.getPixelReader();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) image.setRGB(x, y, pixelReader.getArgb(x, y));
        }
        Path folder = Path.of("target", "ui-review");
        Files.createDirectories(folder);
        ImageIO.write(image, "png", folder.resolve(filename).toFile());
    }

    private static final class UiFixture {
        private final UserAccountDao accounts = new UserAccountDao();
        private final SessionManager sessions = new SessionManager();
        private final CategoryDao categoryDao = new CategoryDao();
        private final FoodDao foodDao = new FoodDao();
        private final PromotionDao promotionDao = new PromotionDao();
        private final CategoryService categoryManagement;
        private final FoodService foodManagement;
        private int baselineFoodCount;
        private long demoCategoryId;
        private String demoCategoryChoice;
        private List<String> categoryChoices = List.of();
        private List<String> foodFilterCategoryChoices = List.of();
        private List<String> usablePromotionChoices = List.of();
        private String expiredPromotionChoice;
        private Long categoryId;
        private Long promotionId;
        private Long foodId;

        private UiFixture() {
            sessions.start(new UserSession(1, "admin", "Quản trị demo", RoleCode.ADMIN));
            categoryManagement = new CategoryService(categoryDao, accounts, sessions);
            foodManagement = new FoodService(foodDao, categoryDao, promotionDao, accounts, sessions);
        }

        private void prepare() throws Exception {
            List<Food> baselineFoods = foodDao.findAll();
            baselineFoodCount = baselineFoods.size();
            Food demoFood = baselineFoods.stream().filter(Food::available).findFirst()
                    .orElseThrow(() -> new SQLException("The UI smoke test requires at least one available food."));
            var demoCategory = categoryDao.findById(demoFood.categoryId())
                    .orElseThrow(() -> new SQLException("The UI smoke test demo food has no category."));
            demoCategoryId = demoCategory.id();
            demoCategoryChoice = categoryLabel(demoCategory.name(), demoCategory.active());

            String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
            categoryId = categoryDao.create("testday4ui_category_" + suffix, "Dữ liệu UI smoke tạm thời");
            assertEquals(CategoryDeactivationResult.DEACTIVATED,
                    categoryDao.deactivateIfNoAvailableFoods(categoryId));
            try (Connection connection = DatabaseConnection.open();
                 PreparedStatement statement = connection.prepareStatement(
                         "INSERT INTO promotions(name, discount_percent, starts_at, ends_at, is_active) "
                                 + "VALUES (?, 5.00, DATE_SUB(CURRENT_TIMESTAMP, INTERVAL 2 DAY), "
                                 + "DATE_SUB(CURRENT_TIMESTAMP, INTERVAL 1 DAY), TRUE)",
                         Statement.RETURN_GENERATED_KEYS)) {
                statement.setString(1, "testday4ui_expired_" + suffix);
                assertEquals(1, statement.executeUpdate());
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    assertTrue(keys.next());
                    promotionId = keys.getLong(1);
                }
            }
            try (Connection connection = DatabaseConnection.open();
                 PreparedStatement statement = connection.prepareStatement(
                         "INSERT INTO foods(category_id, promotion_id, name, description, price, image_path, is_available) "
                                 + "VALUES (?, ?, ?, ?, ?, NULL, FALSE)", Statement.RETURN_GENERATED_KEYS)) {
                statement.setLong(1, categoryId);
                statement.setLong(2, promotionId);
                statement.setString(3, "testday4ui_food_" + suffix);
                statement.setString(4, "Dữ liệu UI smoke tạm thời");
                statement.setBigDecimal(5, new BigDecimal("1.00"));
                assertEquals(1, statement.executeUpdate());
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    assertTrue(keys.next());
                    foodId = keys.getLong(1);
                }
            }

            categoryChoices = categoryDao.findAll().stream()
                    .map(category -> categoryLabel(category.name(), category.active())).toList();
            List<String> filterChoices = new ArrayList<>();
            filterChoices.add("Tất cả danh mục");
            filterChoices.addAll(categoryChoices);
            foodFilterCategoryChoices = List.copyOf(filterChoices);
            usablePromotionChoices = promotionDao.findUsableNow().stream()
                    .map(promotion -> promotion.name() + " (đang áp dụng được)").toList();
            expiredPromotionChoice = "testday4ui_expired_" + suffix + " (đã hết hạn)";
        }

        private int expectedFoodCount() {
            return baselineFoodCount + 1;
        }

        private long demoCategoryId() {
            return demoCategoryId;
        }

        private long foodId() {
            if (foodId == null) throw new IllegalStateException("The UI smoke food fixture is not ready.");
            return foodId;
        }

        private String demoCategoryChoice() {
            return demoCategoryChoice;
        }

        private List<String> categoryChoices() {
            return categoryChoices;
        }

        private List<String> foodFilterCategoryChoices() {
            return foodFilterCategoryChoices;
        }

        private List<String> expectedPromotionChoices(boolean create) {
            List<String> choices = new ArrayList<>();
            choices.add("Không áp dụng khuyến mại");
            choices.addAll(usablePromotionChoices);
            if (!create) choices.add(expiredPromotionChoice);
            return List.copyOf(choices);
        }

        private static String categoryLabel(String name, boolean active) {
            return name + (active ? "" : " (Ngừng sử dụng)");
        }

        private void cleanup() throws SQLException {
            SQLException failure = null;
            if (foodId != null) {
                try { foodDao.delete(foodId); }
                catch (SQLException exception) { failure = exception; }
            }
            if (promotionId != null) {
                try (Connection connection = DatabaseConnection.open();
                     PreparedStatement statement = connection.prepareStatement("DELETE FROM promotions WHERE id = ?")) {
                    statement.setLong(1, promotionId);
                    statement.executeUpdate();
                } catch (SQLException exception) {
                    if (failure == null) failure = exception;
                    else failure.addSuppressed(exception);
                }
            }
            if (categoryId != null) {
                try { categoryDao.delete(categoryId); }
                catch (SQLException exception) {
                    if (failure == null) failure = exception;
                    else failure.addSuppressed(exception);
                }
            }
            if (failure != null) throw failure;
        }
    }
}
