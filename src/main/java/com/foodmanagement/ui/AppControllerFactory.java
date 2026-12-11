package com.foodmanagement.ui;

import com.foodmanagement.security.SessionManager;
import com.foodmanagement.service.AccountManagementService;
import com.foodmanagement.service.AuthenticationService;
import com.foodmanagement.service.CategoryService;
import com.foodmanagement.service.FoodService;
import com.foodmanagement.ui.controller.AccountFormController;
import com.foodmanagement.ui.controller.AccountsController;
import com.foodmanagement.ui.controller.CategoriesController;
import com.foodmanagement.ui.controller.CategoryFormController;
import com.foodmanagement.ui.controller.FoodFormController;
import com.foodmanagement.ui.controller.FoodsController;
import com.foodmanagement.ui.controller.LoginController;
import com.foodmanagement.ui.controller.MainController;
import com.foodmanagement.ui.controller.PasswordDialogController;

public final class AppControllerFactory {
    private final AuthenticationService authentication;
    private final AccountManagementService accounts;
    private final CategoryService categories;
    private final FoodService foods;
    private final SessionManager sessions;
    private final AppNavigator navigator;

    public AppControllerFactory(AuthenticationService authentication, AccountManagementService accounts,
                                CategoryService categories,
                                FoodService foods,
                                SessionManager sessions, AppNavigator navigator) {
        this.authentication = authentication;
        this.accounts = accounts;
        this.categories = categories;
        this.foods = foods;
        this.sessions = sessions;
        this.navigator = navigator;
    }

    public Object create(Class<?> type) {
        if (type == LoginController.class) return new LoginController(authentication, navigator);
        if (type == MainController.class) return new MainController(authentication, sessions, navigator);
        if (type == AccountsController.class) return new AccountsController(accounts, sessions, navigator);
        if (type == CategoriesController.class) return new CategoriesController(categories, sessions, navigator);
        if (type == CategoryFormController.class) return new CategoryFormController(categories, sessions, navigator);
        if (type == FoodsController.class) return new FoodsController(foods, sessions, navigator);
        if (type == FoodFormController.class) return new FoodFormController(foods, sessions, navigator);
        if (type == AccountFormController.class) return new AccountFormController(accounts, sessions);
        if (type == PasswordDialogController.class) return new PasswordDialogController(authentication, accounts);
        throw new IllegalArgumentException("Controller not registered: " + type.getName());
    }
}
