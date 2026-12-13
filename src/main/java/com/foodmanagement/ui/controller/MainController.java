package com.foodmanagement.ui.controller;

import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import com.foodmanagement.service.AuthenticationService;
import com.foodmanagement.ui.AppNavigator;
import com.foodmanagement.ui.IconFactory;
import com.foodmanagement.ui.UiDialogs;
import com.foodmanagement.ui.UiErrors;
import javafx.fxml.FXML;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.io.IOException;

public final class MainController {
    private final AuthenticationService authentication;
    private final SessionManager sessions;
    private final AppNavigator navigator;

    @FXML private VBox contentArea;
    @FXML private Label sectionTitle;
    @FXML private Label fullNameLabel;
    @FXML private Label roleLabel;
    @FXML private Label accountInitialLabel;
    @FXML private StackPane brandMark;
    @FXML private ToggleButton homeNavButton;
    @FXML private ToggleButton categoriesNavButton;
    @FXML private ToggleButton foodsNavButton;
    @FXML private ToggleButton promotionsNavButton;
    @FXML private ToggleButton tablesNavButton;
    @FXML private ToggleButton salesNavButton;
    @FXML private ToggleButton accountsNavButton;
    @FXML private MenuButton accountMenu;
    @FXML private MenuItem changePasswordItem;
    @FXML private MenuItem logoutItem;

    public MainController(AuthenticationService authentication, SessionManager sessions, AppNavigator navigator) {
        this.authentication = authentication;
        this.sessions = sessions;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        UserSession session = sessions.requireSession();
        fullNameLabel.setText(session.fullName());
        fullNameLabel.setMaxWidth(160);
        fullNameLabel.setTextOverrun(javafx.scene.control.OverrunStyle.ELLIPSIS);
        roleLabel.setText(session.role() == RoleCode.ADMIN ? "Quản trị viên" : "Nhân viên");
        String displayName = session.fullName().strip();
        accountInitialLabel.setText(displayName.isEmpty()
                ? "?" : displayName.substring(0, 1).toUpperCase(java.util.Locale.forLanguageTag("vi")));

        brandMark.getChildren().setAll(IconFactory.create(IconFactory.Name.BRAND));
        homeNavButton.setGraphic(IconFactory.create(IconFactory.Name.OVERVIEW));
        categoriesNavButton.setGraphic(IconFactory.create(IconFactory.Name.CATEGORY));
        foodsNavButton.setGraphic(IconFactory.create(IconFactory.Name.FOOD));
        promotionsNavButton.setGraphic(IconFactory.create(IconFactory.Name.PROMOTION));
        tablesNavButton.setGraphic(IconFactory.create(IconFactory.Name.TABLES));
        salesNavButton.setGraphic(IconFactory.create(IconFactory.Name.SALES));
        accountsNavButton.setGraphic(IconFactory.create(IconFactory.Name.ACCOUNTS));
        changePasswordItem.setGraphic(IconFactory.create(IconFactory.Name.KEY));
        logoutItem.setGraphic(IconFactory.create(IconFactory.Name.LOGOUT));
        boolean isAdmin = session.role() == RoleCode.ADMIN;
        categoriesNavButton.setVisible(isAdmin);
        categoriesNavButton.setManaged(isAdmin);
        foodsNavButton.setVisible(isAdmin);
        foodsNavButton.setManaged(isAdmin);
        promotionsNavButton.setVisible(isAdmin);
        promotionsNavButton.setManaged(isAdmin);
        accountsNavButton.setVisible(isAdmin);
        accountsNavButton.setManaged(isAdmin);
        tablesNavButton.setVisible(true);
        tablesNavButton.setManaged(true);
        salesNavButton.setVisible(true);
        salesNavButton.setManaged(true);
        showHome();
    }

    @FXML
    private void showHome() {
        UserSession session = sessions.requireSession();
        homeNavButton.setSelected(true);
        categoriesNavButton.setSelected(false);
        foodsNavButton.setSelected(false);
        promotionsNavButton.setSelected(false);
        tablesNavButton.setSelected(false);
        salesNavButton.setSelected(false);
        accountsNavButton.setSelected(false);
        sectionTitle.setText("Tổng quan");

        VBox home = new VBox(20);
        home.getStyleClass().add("home-content");

        VBox introduction = new VBox(8);
        introduction.getStyleClass().add("home-introduction");
        Label title = new Label("Xin chào, " + session.fullName());
        title.getStyleClass().add("home-title");
        Label description = new Label(session.role() == RoleCode.ADMIN
                ? "Bạn đang đăng nhập với quyền quản trị viên. Quản lý quyền truy cập của đội ngũ tại đây."
                : "Bạn đang đăng nhập với quyền nhân viên. Tài khoản và quyền truy cập của bạn được quản lý tại đây.");
        description.getStyleClass().add("home-note");
        description.setWrapText(true);
        description.setMaxWidth(620);
        introduction.getChildren().addAll(title, description);

        Label actionsTitle = new Label("Thao tác thường dùng");
        actionsTitle.getStyleClass().add("section-heading");
        HBox actions = new HBox(10);
        actions.getStyleClass().add("home-actions");
        Button passwordAction = new Button("Đổi mật khẩu");
        passwordAction.getStyleClass().add("secondary-button");
        passwordAction.setGraphic(IconFactory.create(IconFactory.Name.KEY));
        passwordAction.setOnAction(event -> changePassword());
        Button tablesAction = new Button("Xem trạng thái bàn");
        tablesAction.setId("tablesActionButton");
        tablesAction.getStyleClass().add("secondary-button");
        tablesAction.setGraphic(IconFactory.create(IconFactory.Name.TABLES));
        tablesAction.setOnAction(event -> showRestaurantTables());
        actions.getChildren().addAll(tablesAction, passwordAction);
        if (session.role() == RoleCode.ADMIN) {
            Button accountAction = new Button("Quản lý tài khoản");
            accountAction.getStyleClass().add("primary-button");
            accountAction.setGraphic(IconFactory.create(IconFactory.Name.ACCOUNTS));
            accountAction.setOnAction(event -> showAccounts());
            actions.getChildren().add(0, accountAction);
        }
        home.getChildren().addAll(introduction, actionsTitle, actions);
        contentArea.getChildren().setAll(home);
    }

    @FXML
    private void showCategories() {
        UserSession session = sessions.current().orElse(null);
        if (session == null) {
            try {
                navigator.showLogin();
            } catch (IOException exception) {
                showError(exception);
            }
            return;
        }
        if (session.role() != RoleCode.ADMIN) {
            showHome();
            return;
        }
        try {
            Parent view = navigator.load("/fxml/categories.fxml");
            contentArea.getChildren().setAll(view);
            sectionTitle.setText("Danh mục");
            homeNavButton.setSelected(false);
            categoriesNavButton.setSelected(true);
            accountsNavButton.setSelected(false);
            foodsNavButton.setSelected(false);
            promotionsNavButton.setSelected(false);
            tablesNavButton.setSelected(false);
            salesNavButton.setSelected(false);
        } catch (IOException exception) {
            showError(exception);
        }
    }

    @FXML
    private void showFoods() {
        UserSession session = sessions.current().orElse(null);
        if (session == null) {
            try {
                navigator.showLogin();
            } catch (IOException exception) {
                showError(exception);
            }
            return;
        }
        if (session.role() != RoleCode.ADMIN) {
            showHome();
            return;
        }
        try {
            Parent view = navigator.load("/fxml/foods.fxml");
            contentArea.getChildren().setAll(view);
            sectionTitle.setText("Món ăn");
            homeNavButton.setSelected(false);
            categoriesNavButton.setSelected(false);
            foodsNavButton.setSelected(true);
            promotionsNavButton.setSelected(false);
            tablesNavButton.setSelected(false);
            salesNavButton.setSelected(false);
            accountsNavButton.setSelected(false);
        } catch (IOException exception) {
            showError(exception);
        }
    }

    @FXML
    private void showAccounts() {
        if (sessions.requireSession().role() != RoleCode.ADMIN) {
            showHome();
            return;
        }
        try {
            Parent view = navigator.load("/fxml/accounts.fxml");
            contentArea.getChildren().setAll(view);
            sectionTitle.setText("Tài khoản");
            homeNavButton.setSelected(false);
            categoriesNavButton.setSelected(false);
            foodsNavButton.setSelected(false);
            promotionsNavButton.setSelected(false);
            tablesNavButton.setSelected(false);
            salesNavButton.setSelected(false);
            accountsNavButton.setSelected(true);
        } catch (IOException exception) {
            showError(exception);
        }
    }

    @FXML
    private void showPromotions() {
        UserSession session = sessions.current().orElse(null);
        if (session == null) {
            try {
                navigator.showLogin();
            } catch (IOException exception) {
                showError(exception);
            }
            return;
        }
        if (session.role() != RoleCode.ADMIN) {
            showHome();
            return;
        }
        try {
            Parent view = navigator.load("/fxml/promotions.fxml");
            contentArea.getChildren().setAll(view);
            sectionTitle.setText("Khuyến mại");
            homeNavButton.setSelected(false);
            categoriesNavButton.setSelected(false);
            foodsNavButton.setSelected(false);
            promotionsNavButton.setSelected(true);
            tablesNavButton.setSelected(false);
            salesNavButton.setSelected(false);
            accountsNavButton.setSelected(false);
        } catch (IOException exception) {
            showError(exception);
        }
    }

    @FXML
    private void showRestaurantTables() {
        if (sessions.current().isEmpty()) {
            try {
                navigator.showLogin();
            } catch (IOException exception) {
                showError(exception);
            }
            return;
        }
        try {
            Parent view = navigator.load("/fxml/restaurant-tables.fxml");
            contentArea.getChildren().setAll(view);
            sectionTitle.setText("Bàn phục vụ");
            homeNavButton.setSelected(false);
            categoriesNavButton.setSelected(false);
            foodsNavButton.setSelected(false);
            promotionsNavButton.setSelected(false);
            tablesNavButton.setSelected(true);
            salesNavButton.setSelected(false);
            accountsNavButton.setSelected(false);
            view.lookup("#searchField").requestFocus();
        } catch (IOException exception) {
            showError(exception);
        }
    }

    @FXML
    private void showSales() {
        UserSession session = sessions.current().orElse(null);
        if (session == null) {
            try {
                navigator.showLogin();
            } catch (IOException exception) {
                showError(exception);
            }
            return;
        }
        if (session.role() != RoleCode.ADMIN && session.role() != RoleCode.STAFF) {
            showHome();
            return;
        }
        try {
            Parent view = navigator.load("/fxml/sales.fxml");
            contentArea.getChildren().setAll(view);
            sectionTitle.setText("Bán hàng");
            homeNavButton.setSelected(false);
            categoriesNavButton.setSelected(false);
            foodsNavButton.setSelected(false);
            promotionsNavButton.setSelected(false);
            tablesNavButton.setSelected(false);
            salesNavButton.setSelected(true);
            accountsNavButton.setSelected(false);
        } catch (IOException exception) {
            showError(exception);
        }
    }

    @FXML
    private void changePassword() {
        try {
            navigator.openModal("/fxml/password-dialog.fxml", "Đổi mật khẩu", 460,
                    PasswordDialogController.class, PasswordDialogController::configureSelf);
        } catch (IOException exception) {
            showError(exception);
        }
    }

    @FXML
    private void logout() {
        authentication.logout();
        try {
            navigator.showLogin();
        } catch (IOException exception) {
            showError(exception);
        }
    }

    private void showError(Throwable failure) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Không thể mở màn hình");
        alert.setHeaderText(null);
        alert.setContentText(UiErrors.message(failure));
        UiDialogs.style(alert, accountMenu);
        alert.showAndWait();
    }
}
