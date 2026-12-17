package com.foodmanagement.ui.controller;

import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import com.foodmanagement.service.AuthenticationService;
import com.foodmanagement.ui.AppNavigator;
import com.foodmanagement.ui.IconFactory;
import com.foodmanagement.ui.UiDialogs;
import com.foodmanagement.ui.UiErrors;
import com.foodmanagement.ui.controller.AIChatController;
import javafx.fxml.FXML;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ToggleButton;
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
    @FXML private VBox managementGroup;
    @FXML private VBox administrationGroup;
    @FXML private ToggleButton homeNavButton;
    @FXML private ToggleButton categoriesNavButton;
    @FXML private ToggleButton foodsNavButton;
    @FXML private ToggleButton promotionsNavButton;
    @FXML private ToggleButton tablesNavButton;
    @FXML private ToggleButton salesNavButton;
    @FXML private ToggleButton historyNavButton;
    @FXML private ToggleButton aiChatNavButton;
    @FXML private ToggleButton statisticsNavButton;
    @FXML private ToggleButton accountsNavButton;
    @FXML private MenuButton accountMenu;
    @FXML private MenuItem changePasswordItem;
    @FXML private MenuItem logoutItem;
    private AIChatController activeAIChat;
    private Long pendingSalesTableId;
    private Long pendingSalesOrderId;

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
        historyNavButton.setGraphic(IconFactory.create(IconFactory.Name.RECEIPT));
        aiChatNavButton.setGraphic(IconFactory.create(IconFactory.Name.ASSISTANT));
        statisticsNavButton.setGraphic(IconFactory.create(IconFactory.Name.STATISTICS));
        accountsNavButton.setGraphic(IconFactory.create(IconFactory.Name.ACCOUNTS));
        changePasswordItem.setGraphic(IconFactory.create(IconFactory.Name.KEY));
        logoutItem.setGraphic(IconFactory.create(IconFactory.Name.LOGOUT));
        boolean isAdmin = session.role() == RoleCode.ADMIN;
        managementGroup.setVisible(isAdmin);
        managementGroup.setManaged(isAdmin);
        administrationGroup.setVisible(isAdmin);
        administrationGroup.setManaged(isAdmin);
        statisticsNavButton.setVisible(isAdmin);
        statisticsNavButton.setManaged(isAdmin);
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
        if (sessions.current().isEmpty()) {
            try { navigator.showLogin(); } catch (IOException exception) { showError(exception); }
            return;
        }
        try {
            Parent view = navigator.load("/fxml/dashboard.fxml", DashboardController.class,
                    controller -> controller.setNavigation(this::openDashboardDestination));
            showContent(view);
        } catch (IOException exception) {
            showError(exception);
            return;
        }
        homeNavButton.setSelected(true);
        categoriesNavButton.setSelected(false);
        foodsNavButton.setSelected(false);
        promotionsNavButton.setSelected(false);
        tablesNavButton.setSelected(false);
        salesNavButton.setSelected(false);
        accountsNavButton.setSelected(false);
        sectionTitle.setText("Tổng quan");
    }

    private void openDashboardDestination(DashboardController.Destination destination) {
        switch (destination) {
            case SALES -> showSales();
            case TABLES -> showRestaurantTables();
            case HISTORY -> showHistory();
            case STATISTICS -> showStatistics();
        }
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
            showContent(view);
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
            showContent(view);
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
            showContent(view);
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
            showContent(view);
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
            showContent(view);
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
    private void showStatistics() {
        UserSession session = sessions.current().orElse(null);
        if (session == null) {
            try { navigator.showLogin(); } catch (IOException exception) { showError(exception); }
            return;
        }
        if (session.role() != RoleCode.ADMIN) {
            showHome();
            return;
        }
        try {
            Parent view = navigator.load("/fxml/statistics.fxml");
            showContent(view);
            sectionTitle.setText("Thống kê");
            statisticsNavButton.setSelected(true);
        } catch (IOException exception) {
            showError(exception);
        }
    }

    @FXML
    private void showHistory() {
        UserSession session = sessions.current().orElse(null);
        if (session == null) {
            try { navigator.showLogin(); } catch (IOException exception) { showError(exception); }
            return;
        }
        if (session.role() != RoleCode.ADMIN && session.role() != RoleCode.STAFF) {
            showHome();
            return;
        }
        try {
            Parent view = navigator.load("/fxml/invoice-history.fxml");
            showContent(view);
            sectionTitle.setText("Lịch sử hóa đơn");
            historyNavButton.setSelected(true);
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
            Parent view = navigator.load("/fxml/sales.fxml", SalesController.class, controller -> {
                if (pendingSalesTableId != null && pendingSalesOrderId != null)
                    controller.openOrderFromRecommendation(pendingSalesTableId, pendingSalesOrderId);
                pendingSalesTableId = null;
                pendingSalesOrderId = null;
            });
            showContent(view);
            sectionTitle.setText("Bán hàng");
            homeNavButton.setSelected(false);
            categoriesNavButton.setSelected(false);
            foodsNavButton.setSelected(false);
            promotionsNavButton.setSelected(false);
            tablesNavButton.setSelected(false);
            salesNavButton.setSelected(true);
            accountsNavButton.setSelected(false);
        } catch (IOException | RuntimeException exception) {
            if (pendingSalesTableId != null) {
                pendingSalesTableId = null; pendingSalesOrderId = null;
                showError(new com.foodmanagement.service.BusinessException(
                        "Đã thêm combo thành công nhưng không thể mở màn hình bán hàng. Hãy mở bàn thủ công."));
            } else showError(exception);
        }
    }

    @FXML
    private void showAIChat() {
        UserSession session = sessions.current().orElse(null);
        if (session == null) {
            releaseActiveChat();
            try { navigator.showLogin(); } catch (IOException exception) { showError(exception); }
            return;
        }
        if (session.role() != RoleCode.ADMIN && session.role() != RoleCode.STAFF) {
            showHome();
            return;
        }
        if (activeAIChat != null) return;
        try {
            AIChatController[] loadedController = new AIChatController[1];
            Parent view = navigator.load("/fxml/ai-chat.fxml", AIChatController.class,
                    controller -> {
                        loadedController[0] = controller;
                        controller.setSessionExpiredAction(this::handleExpiredSession);
                        controller.setOrderAddedAction(order -> {
                            pendingSalesTableId = order.tableId();
                            pendingSalesOrderId = order.id();
                            showSales();
                        });
                    });
            showContent(view);
            activeAIChat = loadedController[0];
            sectionTitle.setText("Trợ lý AI");
            aiChatNavButton.setSelected(true);
        } catch (IOException | RuntimeException exception) {
            showError(exception);
        }
    }

    private void showContent(Parent view) {
        releaseActiveChat();
        VBox.setVgrow(view, javafx.scene.layout.Priority.ALWAYS);
        contentArea.getChildren().setAll(view);
    }

    private void releaseActiveChat() {
        if (activeAIChat != null) {
            activeAIChat.disposeView();
            activeAIChat = null;
        }
    }

    private void handleExpiredSession() {
        releaseActiveChat();
        authentication.logout();
        try { navigator.showLogin(); }
        catch (IOException exception) { showError(exception); }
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
        releaseActiveChat();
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
