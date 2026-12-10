package com.foodmanagement.ui.controller;

import com.foodmanagement.model.AccountSummary;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.service.AccountManagementService;
import com.foodmanagement.ui.AppNavigator;
import com.foodmanagement.ui.IconFactory;
import com.foodmanagement.ui.UiDialogs;
import com.foodmanagement.ui.UiErrors;
import com.foodmanagement.ui.UiTaskRunner;
import javafx.animation.PauseTransition;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Side;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

public final class AccountsController {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private final AccountManagementService accounts;
    private final SessionManager sessions;
    private final AppNavigator navigator;
    private final PauseTransition searchDelay = new PauseTransition(Duration.millis(250));

    @FXML private TextField searchField;
    @FXML private ComboBox<String> roleFilter;
    @FXML private ComboBox<String> statusFilter;
    @FXML private TableView<AccountSummary> accountTable;
    @FXML private TableColumn<AccountSummary, String> usernameColumn;
    @FXML private TableColumn<AccountSummary, String> fullNameColumn;
    @FXML private TableColumn<AccountSummary, String> roleColumn;
    @FXML private TableColumn<AccountSummary, String> statusColumn;
    @FXML private TableColumn<AccountSummary, String> createdColumn;
    @FXML private TableColumn<AccountSummary, AccountSummary> actionsColumn;
    @FXML private javafx.scene.layout.StackPane searchIconPlaceholder;
    @FXML private Button addButton;
    @FXML private Button refreshButton;
    @FXML private Label resultLabel;

    public AccountsController(AccountManagementService accounts, SessionManager sessions, AppNavigator navigator) {
        this.accounts = accounts;
        this.sessions = sessions;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        searchIconPlaceholder.getChildren().setAll(IconFactory.create(IconFactory.Name.SEARCH));
        refreshButton.setGraphic(IconFactory.create(IconFactory.Name.REFRESH));
        HBox searchBox = (HBox) searchIconPlaceholder.getParent();
        searchField.focusedProperty().addListener((observable, wasFocused, isFocused) -> {
            if (isFocused) searchBox.getStyleClass().add("search-box-focused");
            else searchBox.getStyleClass().remove("search-box-focused");
        });
        addButton.setGraphic(IconFactory.create(IconFactory.Name.ADD));
        accountTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        usernameColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().username()));
        fullNameColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().fullName()));
        roleColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().roleName()));
        statusColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                cell.getValue().active() ? "Đang hoạt động" : "Đã vô hiệu hóa"));
        statusColumn.setCellFactory(column -> new TableCell<>() {
            private final Circle indicator = new Circle(4);
            private final Label label = new Label();
            private final HBox status = new HBox(8, indicator, label);

            {
                status.getStyleClass().add("account-status");
                label.getStyleClass().add("table-status-text");
                setGraphic(status);
            }

            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                AccountSummary account = getTableRow() == null ? null : getTableRow().getItem();
                label.setText(item);
                indicator.getStyleClass().setAll("status-indicator",
                        account != null && account.active() ? "is-active" : "is-inactive");
                setText(null);
                setGraphic(status);
            }
        });
        createdColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().createdAt() == null
                ? "—" : cell.getValue().createdAt().format(DATE_FORMAT)));
        actionsColumn.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue()));
        actionsColumn.setCellFactory(column -> new TableCell<>() {
            private final Button menuButton = new Button();

            {
                menuButton.getStyleClass().add("icon-button");
                menuButton.setGraphic(IconFactory.create(IconFactory.Name.MORE));
                menuButton.setTooltip(new Tooltip("Thao tác với tài khoản"));
                menuButton.setAccessibleText("Thao tác với tài khoản trong hàng này");
                menuButton.setOnAction(event -> {
                    AccountSummary account = getItem();
                    if (account != null) buildMenu(account).show(menuButton, Side.BOTTOM, 0, 0);
                });
            }

            @Override
            protected void updateItem(AccountSummary account, boolean empty) {
                super.updateItem(account, empty);
                setText(null);
                setGraphic(empty || account == null ? null : menuButton);
            }
        });
        accountTable.widthProperty().addListener((observable, oldWidth, width) ->
                createdColumn.setVisible(width.doubleValue() >= 850));

        roleFilter.setItems(FXCollections.observableArrayList("Mọi vai trò", "Quản trị viên", "Nhân viên"));
        roleFilter.getSelectionModel().selectFirst();
        statusFilter.setItems(FXCollections.observableArrayList("Mọi trạng thái", "Đang hoạt động", "Đã vô hiệu hóa"));
        statusFilter.getSelectionModel().selectFirst();
        searchDelay.setOnFinished(event -> refresh());
        searchField.textProperty().addListener((observable, oldValue, newValue) -> searchDelay.playFromStart());
        roleFilter.valueProperty().addListener((observable, oldValue, newValue) -> refresh());
        statusFilter.valueProperty().addListener((observable, oldValue, newValue) -> refresh());
        refresh();
    }

    @FXML
    private void refresh() {
        loadAccounts();
    }

    @FXML
    private void addAccount() {
        try {
            navigator.openModal("/fxml/account-form.fxml", "Thêm tài khoản", 500,
                    AccountFormController.class, controller -> controller.configureCreate(this::loadAccounts));
        } catch (IOException exception) {
            showError(exception);
        }
    }

    private void editAccount(AccountSummary selected) {
        try {
            navigator.openModal("/fxml/account-form.fxml", "Chỉnh sửa tài khoản", 500,
                    AccountFormController.class, controller -> controller.configureEdit(selected, this::loadAccounts));
        } catch (IOException exception) {
            showError(exception);
        }
    }

    private void resetPassword(AccountSummary selected) {
        if (selected.id() == sessions.requireSession().accountId()) {
            showInformation("Để đổi mật khẩu của mình, hãy dùng mục Đổi mật khẩu.");
            return;
        }
        try {
            navigator.openModal("/fxml/password-dialog.fxml", "Đặt lại mật khẩu", 460,
                    PasswordDialogController.class, controller -> controller.configureReset(selected));
        } catch (IOException exception) {
            showError(exception);
        }
    }

    private ContextMenu buildMenu(AccountSummary selected) {
        ContextMenu menu = new ContextMenu();
        MenuItem edit = new MenuItem("Chỉnh sửa");
        edit.setGraphic(IconFactory.create(IconFactory.Name.EDIT));
        edit.setOnAction(event -> editAccount(selected));

        MenuItem reset = new MenuItem("Đặt lại mật khẩu");
        reset.setGraphic(IconFactory.create(IconFactory.Name.KEY));
        reset.setDisable(selected.id() == sessions.requireSession().accountId());
        reset.setOnAction(event -> resetPassword(selected));

        boolean canChangeStatus = selected.id() != sessions.requireSession().accountId();
        MenuItem state = new MenuItem(selected.active() ? "Vô hiệu hóa" : "Kích hoạt");
        state.setGraphic(IconFactory.create(selected.active()
                ? IconFactory.Name.DISABLE : IconFactory.Name.ACTIVATE));
        state.setDisable(!canChangeStatus);
        state.setOnAction(event -> confirmStatusChange(selected));
        menu.getItems().addAll(edit, reset, state);
        return menu;
    }

    private void confirmStatusChange(AccountSummary selected) {
        boolean newState = !selected.active();
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle(newState ? "Kích hoạt tài khoản" : "Vô hiệu hóa tài khoản");
        confirm.setHeaderText(newState ? "Kích hoạt tài khoản" : "Vô hiệu hóa tài khoản");
        confirm.setContentText(newState
                ? "Cho phép " + selected.username() + " đăng nhập trở lại?"
                : "Tài khoản " + selected.username() + " sẽ không thể đăng nhập. Tiếp tục?");
        UiDialogs.style(confirm, accountTable);
        if (confirm.showAndWait().filter(javafx.scene.control.ButtonType.OK::equals).isEmpty()) return;
        setBusy(true);
        UiTaskRunner.run(() -> accounts.setActive(selected.id(), newState), () -> {
            setBusy(false);
            loadAccounts();
        }, failure -> {
            setBusy(false);
            showError(failure);
        });
    }

    private void loadAccounts() {
        if (accountTable == null) return;
        String query = searchField.getText();
        String selectedRole = roleFilter.getValue();
        String roleCode = "Quản trị viên".equals(selectedRole) ? "ADMIN"
                : "Nhân viên".equals(selectedRole) ? "STAFF" : null;
        Boolean active = "Đang hoạt động".equals(statusFilter.getValue()) ? Boolean.TRUE
                : "Đã vô hiệu hóa".equals(statusFilter.getValue()) ? Boolean.FALSE : null;
        resultLabel.setText("Đang tải tài khoản…");
        setBusy(true);
        AtomicReference<List<AccountSummary>> loadedRows = new AtomicReference<>();
        UiTaskRunner.run(() -> loadedRows.set(accounts.search(query, roleCode, active)), () -> {
            List<AccountSummary> rows = loadedRows.get();
            accountTable.setItems(FXCollections.observableArrayList(rows));
            resultLabel.setText(rows.isEmpty() ? "Không tìm thấy tài khoản phù hợp." : rows.size() + " tài khoản");
            setBusy(false);
        }, failure -> {
            setBusy(false);
            accountTable.getItems().clear();
            resultLabel.setText(UiErrors.message(failure));
        });
    }

    private void setBusy(boolean busy) {
        if (addButton == null) return;
        searchField.setDisable(busy);
        roleFilter.setDisable(busy);
        statusFilter.setDisable(busy);
        accountTable.setDisable(busy);
        addButton.setDisable(busy);
        refreshButton.setDisable(busy);
    }

    private void showInformation(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message);
        alert.setTitle("Thông tin");
        alert.setHeaderText(null);
        UiDialogs.style(alert, accountTable);
        alert.showAndWait();
    }

    private void showError(Throwable failure) {
        Alert alert = new Alert(Alert.AlertType.ERROR, UiErrors.message(failure));
        alert.setTitle("Không thể hoàn tất thao tác");
        alert.setHeaderText(null);
        UiDialogs.style(alert, accountTable);
        alert.showAndWait();
    }
}
