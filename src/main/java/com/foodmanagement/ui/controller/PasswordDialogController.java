package com.foodmanagement.ui.controller;

import com.foodmanagement.model.AccountSummary;
import com.foodmanagement.service.AccountManagementService;
import com.foodmanagement.service.AuthenticationService;
import com.foodmanagement.ui.IconFactory;
import com.foodmanagement.ui.UiDialogs;
import com.foodmanagement.ui.UiErrors;
import com.foodmanagement.ui.UiTaskRunner;
import com.foodmanagement.ui.component.PasswordInput;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

public final class PasswordDialogController {
    private final AuthenticationService authentication;
    private final AccountManagementService accounts;
    private boolean resetMode;
    private long accountId;

    @FXML private Label titleLabel;
    @FXML private Label contextLabel;
    @FXML private VBox currentPasswordGroup;
    @FXML private PasswordInput currentPasswordInput;
    @FXML private PasswordInput newPasswordInput;
    @FXML private PasswordInput confirmationInput;
    @FXML private Label messageLabel;
    @FXML private Button saveButton;
    @FXML private Button cancelButton;
    @FXML private VBox dialogRoot;

    public PasswordDialogController(AuthenticationService authentication, AccountManagementService accounts) {
        this.authentication = authentication;
        this.accounts = accounts;
    }

    @FXML
    private void initialize() {
        currentPasswordInput.setOnAction(event -> newPasswordInput.requestInputFocus());
        newPasswordInput.setOnAction(event -> confirmationInput.requestInputFocus());
        confirmationInput.setOnAction(event -> save());
        saveButton.setGraphic(IconFactory.create(IconFactory.Name.KEY));
    }

    public void configureSelf() {
        resetMode = false;
        titleLabel.setText("Đổi mật khẩu");
        contextLabel.setText("Xác minh mật khẩu hiện tại trước khi đặt mật khẩu mới.");
        currentPasswordGroup.setVisible(true);
        currentPasswordGroup.setManaged(true);
    }

    public void configureReset(AccountSummary account) {
        resetMode = true;
        accountId = account.id();
        titleLabel.setText("Đặt lại mật khẩu");
        contextLabel.setText("Đặt mật khẩu mới cho tài khoản " + account.username() + ".");
        currentPasswordGroup.setVisible(false);
        currentPasswordGroup.setManaged(false);
    }

    @FXML
    private void save() {
        if (saveButton.isDisabled()) return;
        String current = currentPasswordInput.getText();
        String password = newPasswordInput.getText();
        String confirmation = confirmationInput.getText();
        setBusy(true);
        messageLabel.getStyleClass().remove("status-error");
        messageLabel.setText("Đang cập nhật…");
        UiTaskRunner.run(() -> {
            if (resetMode) accounts.resetPassword(accountId, password, confirmation);
            else authentication.changeOwnPassword(current, password, confirmation);
        }, () -> {
            Alert alert = new Alert(Alert.AlertType.INFORMATION,
                    resetMode ? "Mật khẩu tài khoản đã được đặt lại." : "Mật khẩu đã được thay đổi.");
            alert.setTitle("Đã cập nhật");
            alert.setHeaderText(null);
            UiDialogs.style(alert, saveButton);
            alert.showAndWait();
            titleLabel.getScene().getWindow().hide();
        }, failure -> {
            setBusy(false);
            messageLabel.setText(UiErrors.message(failure));
            if (!messageLabel.getStyleClass().contains("status-error")) messageLabel.getStyleClass().add("status-error");
        });
    }

    @FXML
    private void cancel() { titleLabel.getScene().getWindow().hide(); }

    private void setBusy(boolean busy) {
        if (busy) {
            if (!dialogRoot.getStyleClass().contains("dialog-busy")) dialogRoot.getStyleClass().add("dialog-busy");
        } else {
            dialogRoot.getStyleClass().remove("dialog-busy");
        }
        saveButton.setDisable(busy);
        cancelButton.setDisable(busy);
        currentPasswordInput.setDisable(busy);
        newPasswordInput.setDisable(busy);
        confirmationInput.setDisable(busy);
    }
}
