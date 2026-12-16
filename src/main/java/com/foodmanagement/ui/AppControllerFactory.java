package com.foodmanagement.ui;

import com.foodmanagement.security.SessionManager;
import com.foodmanagement.ai.AIRecommendationGateway;
import com.foodmanagement.ui.AIChatConversationState;
import com.foodmanagement.service.AccountManagementService;
import com.foodmanagement.service.AuthenticationService;
import com.foodmanagement.service.CategoryService;
import com.foodmanagement.service.FoodService;
import com.foodmanagement.service.InvoicePdfService;
import com.foodmanagement.service.InvoiceHistoryService;
import com.foodmanagement.service.StatisticsService;
import com.foodmanagement.service.DashboardService;
import com.foodmanagement.service.OrderService;
import com.foodmanagement.service.RecommendationOrderService;
import com.foodmanagement.service.OrderPricingService;
import com.foodmanagement.service.PaymentService;
import com.foodmanagement.service.PromotionService;
import com.foodmanagement.service.RestaurantTableService;
import com.foodmanagement.ui.controller.AccountFormController;
import com.foodmanagement.ui.controller.AccountsController;
import com.foodmanagement.ui.controller.CategoriesController;
import com.foodmanagement.ui.controller.CategoryFormController;
import com.foodmanagement.ui.controller.FoodFormController;
import com.foodmanagement.ui.controller.FoodsController;
import com.foodmanagement.ui.controller.LoginController;
import com.foodmanagement.ui.controller.MainController;
import com.foodmanagement.ui.controller.PasswordDialogController;
import com.foodmanagement.ui.controller.PaymentDialogController;
import com.foodmanagement.ui.controller.PromotionFormController;
import com.foodmanagement.ui.controller.PromotionsController;
import com.foodmanagement.ui.controller.RestaurantTablesController;
import com.foodmanagement.ui.controller.RestaurantTableFormController;
import com.foodmanagement.ui.controller.SalesController;
import com.foodmanagement.ui.controller.InvoiceHistoryController;
import com.foodmanagement.ui.controller.InvoiceHistoryDetailController;
import com.foodmanagement.ui.controller.StatisticsController;
import com.foodmanagement.ui.controller.DashboardController;
import com.foodmanagement.ui.controller.AIChatController;

public final class AppControllerFactory {
    private final AuthenticationService authentication;
    private final AccountManagementService accounts;
    private final CategoryService categories;
    private final FoodService foods;
    private final PromotionService promotions;
    private final RestaurantTableService restaurantTables;
    private final OrderService orders;
    private final PaymentService payments;
    private final InvoiceHistoryService history;
    private final StatisticsService statistics;
    private final DashboardService dashboard;
    private final InvoicePdfService invoicePdfs;
    private final InvoicePdfExportActions invoicePdfExportActions;
    private final SessionManager sessions;
    private final AppNavigator navigator;
    private AIRecommendationGateway aiRecommendations;
    private AIChatConversationState aiChatConversation;

    public AppControllerFactory(AuthenticationService authentication, AccountManagementService accounts,
                                CategoryService categories,
                                FoodService foods,
                                PromotionService promotions,
                                RestaurantTableService restaurantTables,
                                SessionManager sessions, AppNavigator navigator) {
        this(authentication, accounts, categories, foods, promotions, restaurantTables,
                null, null, sessions, navigator);
    }

    public AppControllerFactory(AuthenticationService authentication, AccountManagementService accounts,
                                CategoryService categories, FoodService foods, PromotionService promotions,
                                RestaurantTableService restaurantTables, OrderService orders,
                                SessionManager sessions, AppNavigator navigator) {
        this(authentication, accounts, categories, foods, promotions, restaurantTables,
                orders, null, sessions, navigator);
    }

    public AppControllerFactory(AuthenticationService authentication, AccountManagementService accounts,
                                CategoryService categories, FoodService foods, PromotionService promotions,
                                RestaurantTableService restaurantTables, OrderService orders,
                                PaymentService payments, SessionManager sessions, AppNavigator navigator) {
        this(authentication, accounts, categories, foods, promotions, restaurantTables, orders, payments,
                sessions, navigator, new InvoicePdfService(), new JavaFxInvoicePdfExportActions());
    }

    public AppControllerFactory(AuthenticationService authentication, AccountManagementService accounts,
                                CategoryService categories, FoodService foods, PromotionService promotions,
                                RestaurantTableService restaurantTables, OrderService orders, PaymentService payments,
                                InvoiceHistoryService history, SessionManager sessions, AppNavigator navigator) {
        this(authentication, accounts, categories, foods, promotions, restaurantTables, orders, payments,
                history, null, sessions, navigator, new InvoicePdfService(), new JavaFxInvoicePdfExportActions());
    }

    public AppControllerFactory(AuthenticationService authentication, AccountManagementService accounts,
                                CategoryService categories, FoodService foods, PromotionService promotions,
                                RestaurantTableService restaurantTables, OrderService orders, PaymentService payments,
                                InvoiceHistoryService history, StatisticsService statistics,
                                SessionManager sessions, AppNavigator navigator) {
        this(authentication, accounts, categories, foods, promotions, restaurantTables, orders, payments,
                history, statistics, sessions, navigator, new InvoicePdfService(), new JavaFxInvoicePdfExportActions());
    }

    public AppControllerFactory(AuthenticationService authentication, AccountManagementService accounts,
                                CategoryService categories, FoodService foods, PromotionService promotions,
                                RestaurantTableService restaurantTables, OrderService orders, PaymentService payments,
                                InvoiceHistoryService history, StatisticsService statistics, DashboardService dashboard,
                                SessionManager sessions, AppNavigator navigator) {
        this(authentication, accounts, categories, foods, promotions, restaurantTables, orders, payments,
                history, statistics, dashboard, sessions, navigator,
                new InvoicePdfService(), new JavaFxInvoicePdfExportActions());
    }

    AppControllerFactory(AuthenticationService authentication, AccountManagementService accounts,
                         CategoryService categories, FoodService foods, PromotionService promotions,
                         RestaurantTableService restaurantTables, OrderService orders,
                         PaymentService payments, SessionManager sessions, AppNavigator navigator,
                         InvoicePdfService invoicePdfs, InvoicePdfExportActions invoicePdfExportActions) {
        this(authentication, accounts, categories, foods, promotions, restaurantTables, orders, payments,
                null, null, sessions, navigator, invoicePdfs, invoicePdfExportActions);
    }

    AppControllerFactory(AuthenticationService authentication, AccountManagementService accounts,
                         CategoryService categories, FoodService foods, PromotionService promotions,
                         RestaurantTableService restaurantTables, OrderService orders,
                         PaymentService payments, InvoiceHistoryService history, SessionManager sessions,
                         AppNavigator navigator, InvoicePdfService invoicePdfs,
                         InvoicePdfExportActions invoicePdfExportActions) {
        this(authentication, accounts, categories, foods, promotions, restaurantTables, orders, payments,
                history, null, sessions, navigator, invoicePdfs, invoicePdfExportActions);
    }

    AppControllerFactory(AuthenticationService authentication, AccountManagementService accounts,
                         CategoryService categories, FoodService foods, PromotionService promotions,
                         RestaurantTableService restaurantTables, OrderService orders,
                         PaymentService payments, InvoiceHistoryService history, StatisticsService statistics,
                         SessionManager sessions, AppNavigator navigator, InvoicePdfService invoicePdfs,
                         InvoicePdfExportActions invoicePdfExportActions) {
        this(authentication, accounts, categories, foods, promotions, restaurantTables, orders, payments,
                history, statistics, null, sessions, navigator, invoicePdfs, invoicePdfExportActions);
    }

    private AppControllerFactory(AuthenticationService authentication, AccountManagementService accounts,
                         CategoryService categories, FoodService foods, PromotionService promotions,
                         RestaurantTableService restaurantTables, OrderService orders,
                         PaymentService payments, InvoiceHistoryService history, StatisticsService statistics,
                         DashboardService dashboard, SessionManager sessions, AppNavigator navigator,
                         InvoicePdfService invoicePdfs, InvoicePdfExportActions invoicePdfExportActions) {
        this.authentication = authentication;
        this.accounts = accounts;
        this.categories = categories;
        this.foods = foods;
        this.promotions = promotions;
        this.restaurantTables = restaurantTables;
        this.orders = orders;
        this.payments = payments;
        this.history = history;
        this.statistics = statistics;
        this.dashboard = dashboard;
        this.invoicePdfs = invoicePdfs;
        this.invoicePdfExportActions = invoicePdfExportActions;
        this.sessions = sessions;
        this.navigator = navigator;
    }

    public Object create(Class<?> type) {
        if (type == LoginController.class) return new LoginController(authentication, navigator);
        if (type == MainController.class) return new MainController(authentication, sessions, navigator);
        if (type == DashboardController.class) {
            sessions.requireSession();
            return new DashboardController(dashboard, sessions);
        }
        if (type == AIChatController.class) {
            var session = sessions.requireSession();
            if (session.role() != com.foodmanagement.security.RoleCode.ADMIN
                    && session.role() != com.foodmanagement.security.RoleCode.STAFF) {
                throw new SecurityException("Bạn không có quyền dùng trợ lý AI.");
            }
            if (aiRecommendations == null || aiChatConversation == null) {
                throw new IllegalStateException("AIRecommendationService is not configured.");
            }
            return new AIChatController(aiRecommendations, sessions, aiChatConversation,
                    new RecommendationOrderService(orders, foods, restaurantTables, new OrderPricingService()));
        }
        if (type == StatisticsController.class) {
            if (sessions.requireSession().role() != com.foodmanagement.security.RoleCode.ADMIN) {
                throw new SecurityException("Chỉ quản trị viên được xem thống kê.");
            }
            if (statistics == null) throw new IllegalStateException("StatisticsService is not configured.");
            return new StatisticsController(statistics);
        }
        if (type == InvoiceHistoryController.class || type == InvoiceHistoryDetailController.class) {
            var session = sessions.requireSession();
            if (session.role() != com.foodmanagement.security.RoleCode.ADMIN
                    && session.role() != com.foodmanagement.security.RoleCode.STAFF) {
                throw new SecurityException("Bạn không có quyền xem hóa đơn.");
            }
            if (history == null) throw new IllegalStateException("InvoiceHistoryService is not configured.");
            if (type == InvoiceHistoryController.class) return new InvoiceHistoryController(history, navigator);
            return new InvoiceHistoryDetailController(history, invoicePdfExportActions);
        }
        if (type == AccountsController.class) return new AccountsController(accounts, sessions, navigator);
        if (type == CategoriesController.class) return new CategoriesController(categories, sessions, navigator);
        if (type == CategoryFormController.class) return new CategoryFormController(categories, sessions, navigator);
        if (type == FoodsController.class) return new FoodsController(foods, sessions, navigator);
        if (type == PromotionsController.class) {
            if (sessions.requireSession().role() != com.foodmanagement.security.RoleCode.ADMIN) {
                throw new SecurityException("Bạn không có quyền quản lý khuyến mại.");
            }
            return new PromotionsController(promotions, sessions, navigator);
        }
        if (type == PromotionFormController.class) {
            if (sessions.requireSession().role() != com.foodmanagement.security.RoleCode.ADMIN) {
                throw new SecurityException("Bạn không có quyền quản lý khuyến mại.");
            }
            return new PromotionFormController(promotions, sessions, navigator);
        }
        if (type == RestaurantTablesController.class) {
            sessions.requireSession();
            return new RestaurantTablesController(restaurantTables, sessions, navigator);
        }
        if (type == SalesController.class) {
            var session = sessions.requireSession();
            if (session.role() != com.foodmanagement.security.RoleCode.ADMIN
                    && session.role() != com.foodmanagement.security.RoleCode.STAFF) {
                throw new SecurityException("Bạn không có quyền thực hiện nghiệp vụ bán hàng.");
            }
            if (orders == null) throw new IllegalStateException("OrderService is not configured.");
            return new SalesController(orders, foods, categories, restaurantTables,
                    payments, sessions, navigator);
        }
        if (type == PaymentDialogController.class) {
            var session = sessions.requireSession();
            if (session.role() != com.foodmanagement.security.RoleCode.ADMIN
                    && session.role() != com.foodmanagement.security.RoleCode.STAFF) {
                throw new SecurityException("Bạn không có quyền thực hiện nghiệp vụ bán hàng.");
            }
            if (orders == null || payments == null) {
                throw new IllegalStateException("PaymentService is not configured.");
            }
            return new PaymentDialogController(payments, orders, sessions, invoicePdfs, invoicePdfExportActions);
        }
        if (type == RestaurantTableFormController.class) {
            if (sessions.requireSession().role() != com.foodmanagement.security.RoleCode.ADMIN) {
                throw new SecurityException("Bạn không có quyền thay đổi thông tin bàn.");
            }
            return new RestaurantTableFormController(restaurantTables, sessions, navigator);
        }
        if (type == FoodFormController.class) return new FoodFormController(foods, sessions, navigator);
        if (type == AccountFormController.class) return new AccountFormController(accounts, sessions);
        if (type == PasswordDialogController.class) return new PasswordDialogController(authentication, accounts);
        throw new IllegalArgumentException("Controller not registered: " + type.getName());
    }

    /** Configures the one application-scoped AI service and session-bound in-memory display state. */
    public void configureAI(AIRecommendationGateway recommendations, AIChatConversationState conversation) {
        this.aiRecommendations = java.util.Objects.requireNonNull(recommendations);
        this.aiChatConversation = java.util.Objects.requireNonNull(conversation);
    }
}
