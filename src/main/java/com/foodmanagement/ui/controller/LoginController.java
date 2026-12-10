package com.foodmanagement.ui.controller;

import com.foodmanagement.service.AuthenticationService;
import com.foodmanagement.ui.AppNavigator;
import com.foodmanagement.ui.IconFactory;
import com.foodmanagement.ui.UiErrors;
import com.foodmanagement.ui.UiTaskRunner;
import com.foodmanagement.ui.component.PasswordInput;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;

import java.io.IOException;

public final class LoginController {
    private final AuthenticationService authentication;
    private final AppNavigator navigator;

    @FXML private StackPane brandMark;
    @FXML private TextField usernameField;
    @FXML private PasswordInput passwordInput;
    @FXML private Button loginButton;
    @FXML private Label messageLabel;

    public LoginController(AuthenticationService authentication, AppNavigator navigator) {
        this.authentication = authentication;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        brandMark.getChildren().setAll(IconFactory.create(IconFactory.Name.BRAND));
        loginButton.setGraphic(IconFactory.create(IconFactory.Name.SIGN_IN));
        passwordInput.setOnAction(event -> login());
        usernameField.setOnAction(event -> passwordInput.requestInputFocus());
    }

    @FXML
    private void login() {
        if (loginButton.isDisabled()) return;
        String username = usernameField.getText();
        String password = passwordInput.getText();
        loginButton.setDisable(true);
        loginButton.setText("Đang xác thực…");
        messageLabel.getStyleClass().removeAll("status-error", "status-success");
        messageLabel.setText("Đang xác thực tài khoản…");
        UiTaskRunner.run(() -> authentication.login(username, password), () -> {
            try {
                navigator.showApplication();
            } catch (IOException exception) {
                authentication.logout();
                restoreButton();
                showError("Không thể mở giao diện chính. Vui lòng thử lại.");
            }
        }, failure -> {
            restoreButton();
            passwordInput.clear();
            showError(UiErrors.message(failure));
            passwordInput.requestInputFocus();
        });
    }

    private void restoreButton() {
        loginButton.setDisable(false);
        loginButton.setText("Đăng nhập");
    }

    private void showError(String message) {
        messageLabel.setText(message);
        if (!messageLabel.getStyleClass().contains("status-error")) messageLabel.getStyleClass().add("status-error");
    }
}
