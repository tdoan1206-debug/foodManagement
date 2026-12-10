package com.foodmanagement.ui.controller;

import com.foodmanagement.model.AccountSummary;
import com.foodmanagement.model.Role;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.service.AccountManagementService;
import com.foodmanagement.ui.IconFactory;
import com.foodmanagement.ui.UiDialogs;
import com.foodmanagement.ui.UiErrors;
import com.foodmanagement.ui.UiTaskRunner;
import com.foodmanagement.ui.component.PasswordInput;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

public final class AccountFormController {
    private final AccountManagementService accounts;
    private final SessionManager sessions;
    private boolean editMode;
    private long accountId;
    private Runnable onSaved = () -> { };
    private String preferredRole;

    @FXML private VBox dialogRoot;
    @FXML private Label titleLabel;
    @FXML private Label contextLabel;
    @FXML private TextField usernameField;
    @FXML private TextField fullNameField;
    @FXML private ComboBox<Role> roleCombo;
    @FXML private VBox passwordFields;
    @FXML private PasswordInput passwordInput;
    @FXML private PasswordInput confirmationInput;
    @FXML private Label messageLabel;
    @FXML private Button saveButton;
    @FXML private Button cancelButton;

    public AccountFormController(AccountManagementService accounts, SessionManager sessions) {
        this.accounts = accounts;
        this.sessions = sessions;
    }

    @FXML
    private void initialize() {
        usernameField.setTextFormatter(new TextFormatter<>(change ->
                change.getControlNewText().length() <= 50 ? change : null));
        fullNameField.setTextFormatter(new TextFormatter<>(change ->
                change.getControlNewText().length() <= 100 ? change : null));
        roleCombo.setConverter(new StringConverter<>() {
            @Override public String toString(Role role) { return role == null ? "" : role.name(); }
            @Override public Role fromString(String value) { return null; }
        });
        passwordInput.setOnAction(event -> save());
        confirmationInput.setOnAction(event -> save());
        saveButton.setGraphic(IconFactory.create(IconFactory.Name.CHECK));
        saveButton.setDisable(true);
        messageLabel.setText("Đang tải vai trò…");

        AtomicReference<List<Role>> loadedRoles = new AtomicReference<>();
        UiTaskRunner.run(() -> loadedRoles.set(accounts.roles()), () -> {
            roleCombo.setItems(FXCollections.observableArrayList(loadedRoles.get()));
            selectRole(preferredRole == null ? "STAFF" : preferredRole);
            if (isCurrentAccount()) roleCombo.setDisable(true);
            saveButton.setDisable(false);
            messageLabel.setText("");
        }, failure -> {
            setError(UiErrors.message(failure));
        });
    }

    public void configureCreate(Runnable onSaved) {
        this.onSaved = onSaved;
        editMode = false;
        titleLabel.setText("Thêm tài khoản");
        contextLabel.setText("Tạo thông tin đăng nhập và chọn vai trò cho nhân viên.");
        usernameField.setDisable(false);
        passwordFields.setVisible(true);
        passwordFields.setManaged(true);
    }

    public void configureEdit(AccountSummary account, Runnable onSaved) {
        this.onSaved = onSaved;
        editMode = true;
        accountId = account.id();
        preferredRole = account.roleCode();
        titleLabel.setText("Chỉnh sửa tài khoản");
        contextLabel.setText("Cập nhật tên hiển thị và vai trò của " + account.username() + ".");
        usernameField.setText(account.username());
        usernameField.setDisable(true);
        fullNameField.setText(account.fullName());
        passwordFields.setVisible(false);
        passwordFields.setManaged(false);
    }

    @FXML
    private void save() {
        if (saveButton.isDisabled()) return;
        Role role = roleCombo.getValue();
        if (role == null) {
            setError("Chọn vai trò cho tài khoản.");
            roleCombo.requestFocus();
            return;
        }
        String username = usernameField.getText();
        String fullName = fullNameField.getText();
        String password = passwordInput.getText();
        String confirmation = confirmationInput.getText();
        setBusy(true);
        messageLabel.getStyleClass().remove("status-error");
        messageLabel.setText("Đang lưu…");
        UiTaskRunner.run(() -> {
            if (editMode) accounts.update(accountId, fullName, role.code());
            else accounts.create(username, fullName, role.code(), password, confirmation);
        }, () -> {
            onSaved.run();
            showNotice(editMode ? "Thông tin tài khoản đã được cập nhật." : "Tài khoản đã được tạo.");
            close();
        }, failure -> {
            setBusy(false);
            setError(UiErrors.message(failure));
        });
    }

    @FXML
    private void cancel() { close(); }

    private void selectRole(String code) {
        roleCombo.getItems().stream().filter(role -> role.code().equals(code)).findFirst().ifPresent(roleCombo::setValue);
    }

    private void setBusy(boolean busy) {
        if (busy) {
            if (!dialogRoot.getStyleClass().contains("dialog-busy")) dialogRoot.getStyleClass().add("dialog-busy");
        } else {
            dialogRoot.getStyleClass().remove("dialog-busy");
        }
        saveButton.setDisable(busy);
        cancelButton.setDisable(busy);
        usernameField.setDisable(busy || editMode);
        fullNameField.setDisable(busy);
        roleCombo.setDisable(busy || isCurrentAccount());
        passwordInput.setDisable(busy);
        confirmationInput.setDisable(busy);
    }

    private void setError(String value) {
        messageLabel.setText(value);
        if (!messageLabel.getStyleClass().contains("status-error")) messageLabel.getStyleClass().add("status-error");
    }

    private boolean isCurrentAccount() {
        return editMode && sessions.current().map(session -> session.accountId() == accountId).orElse(false);
    }

    private void showNotice(String value) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, value);
        alert.setTitle("Đã lưu");
        alert.setHeaderText(null);
        UiDialogs.style(alert, saveButton);
        alert.showAndWait();
    }

    private void close() { titleLabel.getScene().getWindow().hide(); }
}
