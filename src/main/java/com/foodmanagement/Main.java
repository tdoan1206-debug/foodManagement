package com.foodmanagement;

import javafx.application.Application;
import javafx.stage.Stage;
import com.foodmanagement.dao.UserAccountDao;
import com.foodmanagement.dao.CategoryDao;
import com.foodmanagement.dao.FoodDao;
import com.foodmanagement.dao.PromotionDao;
import com.foodmanagement.dao.RestaurantTableDao;
import com.foodmanagement.dao.OrderDao;
import com.foodmanagement.dao.InvoiceDao;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.service.AccountManagementService;
import com.foodmanagement.service.AuthenticationService;
import com.foodmanagement.service.CategoryService;
import com.foodmanagement.service.FoodService;
import com.foodmanagement.service.PromotionService;
import com.foodmanagement.service.RestaurantTableService;
import com.foodmanagement.service.OrderService;
import com.foodmanagement.service.PaymentService;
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
        CategoryService categoryManagement = new CategoryService(new CategoryDao(), accountDao, sessions);
        FoodService foodManagement = new FoodService(new FoodDao(), new CategoryDao(), new PromotionDao(),
                accountDao, sessions);
        PromotionService promotionManagement = new PromotionService(new PromotionDao(), accountDao, sessions);
        RestaurantTableService restaurantTables = new RestaurantTableService(new RestaurantTableDao(), accountDao,
                sessions);
        OrderService orders = new OrderService(new OrderDao(), accountDao, sessions);
        PaymentService payments = new PaymentService(new InvoiceDao(), accountDao, sessions);
        navigator.setControllerFactory(new AppControllerFactory(authentication, accountManagement,
                categoryManagement, foodManagement, promotionManagement, restaurantTables,
                orders, payments, sessions, navigator));
        navigator.showLogin();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
