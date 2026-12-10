package com.foodmanagement.ui;

import com.foodmanagement.dao.UserAccountDao;
import com.foodmanagement.model.Role;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import com.foodmanagement.service.AccountManagementService;
import com.foodmanagement.service.AuthenticationService;
import com.foodmanagement.ui.component.PasswordInput;
import com.foodmanagement.ui.controller.AccountFormController;
import com.foodmanagement.ui.controller.PasswordDialogController;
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
import javafx.scene.control.ToggleButton;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Set;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class FxmlSmokeIntegrationTest {
    @Test
    void loginShellAccountAndPasswordViewsLoadOnJavaFx() throws Exception {
        Assumptions.assumeTrue(Boolean.getBoolean("foodmanagement.integrationTest")
                        && Files.isRegularFile(Path.of("database.properties")),
                "NOT TESTED: UI integration smoke test requires the local database environment");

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
                UserAccountDao dao = new UserAccountDao();
                SessionManager sessions = new SessionManager();
                sessionsReference.set(sessions);
                sessions.start(new UserSession(1, "admin", "Quản trị demo", RoleCode.ADMIN));
                PasswordHasher passwords = new PasswordHasher();
                AppNavigator navigator = new AppNavigator(stage);
                navigatorReference.set(navigator);
                AuthenticationService authentication = new AuthenticationService(dao, sessions, passwords);
                authenticationReference.set(authentication);
                AccountManagementService accountManagement = new AccountManagementService(dao, sessions, passwords);
                navigator.setControllerFactory(new AppControllerFactory(authentication, accountManagement, sessions, navigator));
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
            Parent accounts = accountsReference.get();
            try {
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
                        () -> openEditDialogAndContinue(stage, navigator, sessionsReference.get(),
                                authenticationReference.get(), failure, reviewComplete),
                        () -> completeReview(reviewComplete));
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
}
