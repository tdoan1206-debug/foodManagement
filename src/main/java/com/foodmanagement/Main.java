package com.foodmanagement;

import javafx.application.Application;
import javafx.stage.Stage;
import com.foodmanagement.dao.UserAccountDao;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.service.AccountManagementService;
import com.foodmanagement.service.AuthenticationService;
import com.foodmanagement.ui.AppControllerFactory;
import com.foodmanagement.ui.AppNavigator;

import java.io.IOException;

/** Entry point for the JavaFX desktop application. */
public final class Main extends Application {
    @Override
    public void start(Stage stage) throws IOException {
        UserAccountDao accountDao = new UserAccountDao();
        SessionManager sessions = new SessionManager();
        PasswordHasher passwords = new PasswordHasher();
        AppNavigator navigator = new AppNavigator(stage);
        AuthenticationService authentication = new AuthenticationService(accountDao, sessions, passwords);
        AccountManagementService accountManagement = new AccountManagementService(accountDao, sessions, passwords);
        navigator.setControllerFactory(new AppControllerFactory(authentication, accountManagement, sessions, navigator));
        navigator.showLogin();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
