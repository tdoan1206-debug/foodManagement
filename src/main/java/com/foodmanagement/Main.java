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
import com.foodmanagement.dao.StatisticsDao;
import com.foodmanagement.ai.AIRecommendationService;
import com.foodmanagement.ai.GeminiAIClient;
import com.foodmanagement.config.GeminiConfig;
import com.foodmanagement.ui.AIChatConversationState;
import com.foodmanagement.dao.DashboardDao;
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
import com.foodmanagement.service.InvoiceHistoryService;
import com.foodmanagement.service.StatisticsService;
import com.foodmanagement.service.DashboardService;
import com.foodmanagement.ui.AppControllerFactory;
import com.foodmanagement.ui.AppNavigator;

import java.io.IOException;

/** Entry point for the JavaFX desktop application. */
public final class Main extends Application {
    private AIRecommendationService aiRecommendations;
    private AIChatConversationState aiChatConversation;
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
        InvoiceDao invoices = new InvoiceDao();
        PaymentService payments = new PaymentService(invoices, accountDao, sessions);
        InvoiceHistoryService history = new InvoiceHistoryService(invoices, accountDao, sessions);
        StatisticsService statistics = new StatisticsService(new StatisticsDao(), accountDao, sessions);
        DashboardService dashboard = new DashboardService(new DashboardDao(), history, statistics, accountDao, sessions);
        aiRecommendations = new AIRecommendationService(foodManagement, categoryManagement, accountDao, sessions,
                new GeminiAIClient(GeminiConfig.fromEnvironment()));
        aiChatConversation = new AIChatConversationState(sessions);
        AppControllerFactory controllers = new AppControllerFactory(authentication, accountManagement,
                categoryManagement, foodManagement, promotionManagement, restaurantTables,
                orders, payments, history, statistics, dashboard, sessions, navigator);
        controllers.configureAI(aiRecommendations, aiChatConversation);
        navigator.setControllerFactory(controllers);
        navigator.showLogin();
    }

    @Override
    public void stop() {
        if (aiRecommendations != null) aiRecommendations.close();
        if (aiChatConversation != null) aiChatConversation.close();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
