package com.foodmanagement.ui;

import com.foodmanagement.dao.UserAccountDao;
import com.foodmanagement.dao.CategoryDao;
import com.foodmanagement.dao.CategoryDeactivationResult;
import com.foodmanagement.dao.FoodDao;
import com.foodmanagement.dao.PromotionDao;
import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.model.Role;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import com.foodmanagement.service.AccountManagementService;
import com.foodmanagement.service.AuthenticationService;
import com.foodmanagement.service.CategoryService;
import com.foodmanagement.service.FoodService;
import com.foodmanagement.ui.component.PasswordInput;
import com.foodmanagement.ui.controller.AccountFormController;
import com.foodmanagement.ui.controller.CategoryFormController;
import com.foodmanagement.ui.controller.FoodFormController;
import com.foodmanagement.ui.controller.PasswordDialogController;
import com.foodmanagement.model.Food;
import javafx.application.Platform;
import javafx.animation.PauseTransition;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.AfterEach;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.SQLException;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class FxmlSmokeIntegrationTest {
    private UiFixture uiFixture;

    @AfterEach
    void cleanupUiFixture() throws Exception {
        if (uiFixture != null) uiFixture.cleanup();
    }

    private UiFixture createUiFixture() throws Exception {
        uiFixture = new UiFixture();
        uiFixture.prepare();
        return uiFixture;
    }

    @Test
    void loginShellAccountAndPasswordViewsLoadOnJavaFx() throws Exception {
        Assumptions.assumeTrue(Boolean.getBoolean("foodmanagement.integrationTest")
                        && Files.isRegularFile(Path.of("database.properties")),
                "NOT TESTED: UI integration smoke test requires the local database environment");

        UiFixture fixture = createUiFixture();

        CountDownLatch toolkitReady = new CountDownLatch(1);
        Platform.startup(() -> {
            Platform.setImplicitExit(false);
            toolkitReady.countDown();
        });
        assertTrue(toolkitReady.await(10, TimeUnit.SECONDS), "JavaFX toolkit did not start");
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
                navigator.setControllerFactory(new AppControllerFactory(authentication, accountManagement,
                        categoryManagement, foodManagement, sessions, navigator));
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
        Thread.sleep(1200);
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
        assertTrue(reviewComplete.await(20, TimeUnit.SECONDS), "JavaFX layout review did not finish");
        if (failure.get() != null) fail("FXML/JavaFX layout review failed", failure.get());
        CountDownLatch stageClosed = new CountDownLatch(1);
        Platform.runLater(() -> {
            stageClosed.countDown();
        });
        assertTrue(stageClosed.await(10, TimeUnit.SECONDS), "JavaFX stage did not close");
        Platform.exit();
        if (failure.get() != null) fail("FXML/JavaFX view failed to load", failure.get());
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

            ToggleButton foodsNavigation = (ToggleButton) shell.lookup("#foodsNavButton");
            foodsNavigation.fire();
            Parent foods = (Parent) contentArea.getChildren().get(0);
            Label foodCount = (Label) foods.lookup("#resultLabel");
            TableView<?> foodTable = (TableView<?>) foods.lookup("#foodTable");
            pollForFoodResult(foodCount, () -> (fixture.expectedFoodCount() + " món ăn").equals(foodCount.getText())
                            && foodTable.getItems().size() == fixture.expectedFoodCount(),
                    failure, reviewComplete, () -> reviewFoodScreen(stage, navigator, shell, contentArea, foods,
                            fixture, sessions, authentication, failure, reviewComplete));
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
            staffShell = stage.getScene().getRoot();
            assertNull(staffShell.lookup("#foodTable"), "STAFF route attempts must return to the authorized application screen");
            saveSnapshot(staffShell, "overview-staff.png");
            ((MenuButton) staffShell.lookup("#accountMenu")).getItems().stream()
                    .filter(item -> "Đăng xuất".equals(item.getText())).findFirst().orElseThrow().fire();
            assertFalse(sessions.isAuthenticated(), "Logout should clear the user session");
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
