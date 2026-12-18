package com.foodmanagement.ui.controller;

import com.foodmanagement.model.Category;
import com.foodmanagement.model.Food;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.service.FoodService;
import com.foodmanagement.service.ImageLoader;
import com.foodmanagement.ui.AppNavigator;
import com.foodmanagement.ui.IconFactory;
import com.foodmanagement.ui.UiDialogs;
import com.foodmanagement.ui.UiErrors;
import com.foodmanagement.ui.UiTaskRunner;
import javafx.animation.PauseTransition;
import javafx.beans.property.ReadOnlyLongWrapper;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.value.ChangeListener;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Side;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.stage.Window;
import javafx.util.Duration;

import java.io.IOException;
import java.text.NumberFormat;
import java.util.Currency;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/** Food management list, filtering and row actions. */
public final class FoodsController {
    private static final List<String> STATUSES = List.of("Tất cả", "Đang bán", "Ngừng bán");

    private final FoodService foods;
    private final ImageLoader imageLoader = new ImageLoader(new com.foodmanagement.service.ImageStorageService());
    private final SessionManager sessions;
    private final AppNavigator navigator;
    private final PauseTransition searchDelay = new PauseTransition(Duration.millis(250));
    private final AtomicLong requestSequence = new AtomicLong();
    private final Map<Long, Category> categoriesById = new HashMap<>();
    private boolean operationInProgress;
    private boolean suppressFilterEvents;
    private boolean disposed;
    private boolean wasAttached;
    private Window observedWindow;
    private ChangeListener<Boolean> showingListener;

    @FXML private VBox viewRoot;
    @FXML private TextField searchField;
    @FXML private ComboBox<CategoryChoice> categoryFilter;
    @FXML private ComboBox<String> statusFilter;
    @FXML private TableView<Food> foodTable;
    @FXML private TableColumn<Food, Number> idColumn;
    @FXML private TableColumn<Food, Food> imageColumn;
    @FXML private TableColumn<Food, String> nameColumn;
    @FXML private TableColumn<Food, String> categoryColumn;
    @FXML private TableColumn<Food, Food> priceColumn;
    @FXML private TableColumn<Food, String> statusColumn;
    @FXML private TableColumn<Food, Food> actionsColumn;
    @FXML private StackPane searchIconPlaceholder;
    @FXML private Button addButton;
    @FXML private Button refreshButton;
    @FXML private Label resultLabel;
    @FXML private Label tablePlaceholder;

    public FoodsController(FoodService foods, SessionManager sessions, AppNavigator navigator) {
        this.foods = foods;
        this.sessions = sessions;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        if (!sessions.current().map(session -> session.role() == RoleCode.ADMIN).orElse(false)) {
            routeToAuthorizedScreen();
            return;
        }
        searchIconPlaceholder.getChildren().setAll(IconFactory.create(IconFactory.Name.SEARCH));
        addButton.setGraphic(IconFactory.create(IconFactory.Name.ADD));
        refreshButton.setGraphic(IconFactory.create(IconFactory.Name.REFRESH));
        foodTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        idColumn.setCellValueFactory(cell -> new ReadOnlyLongWrapper(cell.getValue().id()));
        imageColumn.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue()));
        imageColumn.setCellFactory(column -> new TableCell<>() {
            private final ImageView image = new ImageView();
            { image.setFitWidth(48); image.setFitHeight(40); image.setPreserveRatio(true); image.setSmooth(true); }
            @Override protected void updateItem(Food food, boolean empty) {
                super.updateItem(food, empty);
                if (empty || food == null) { setGraphic(null); return; }
                image.setImage(imageLoader.loadFood(food.id(), food.imagePath(), 48, 40));
                setGraphic(image);
                setText(null);
            }
        });
        nameColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().name()));
        categoryColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(categoryName(cell.getValue().categoryId())));
        priceColumn.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue()));
        priceColumn.setCellFactory(column -> new TableCell<>() {
            private final NumberFormat format = createCurrencyFormat();

            @Override
            protected void updateItem(Food food, boolean empty) {
                super.updateItem(food, empty);
                setText(empty || food == null ? null : format.format(food.price()));
                setAlignment(javafx.geometry.Pos.CENTER_RIGHT);
            }
        });
        statusColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                cell.getValue().available() ? "Đang bán" : "Ngừng bán"));
        statusColumn.setCellFactory(column -> new TableCell<>() {
            private final Circle indicator = new Circle(4);
            private final Label label = new Label();
            private final HBox status = new HBox(8, indicator, label);

            {
                status.getStyleClass().add("food-status");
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
                Food row = getTableRow() == null ? null : getTableRow().getItem();
                label.setText(item);
                indicator.getStyleClass().setAll("status-indicator",
                        row != null && row.available() ? "is-active" : "is-inactive");
                setText(null);
                setGraphic(status);
            }
        });
        actionsColumn.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue()));
        actionsColumn.setCellFactory(column -> new TableCell<>() {
            private final Button menuButton = new Button();

            {
                menuButton.getStyleClass().add("icon-button");
                menuButton.setGraphic(IconFactory.create(IconFactory.Name.MORE));
                menuButton.setTooltip(new Tooltip("Thao tác với món ăn"));
                menuButton.setAccessibleText("Thao tác với món ăn trong hàng này");
                menuButton.setOnAction(event -> {
                    Food row = getItem();
                    if (row != null) buildMenu(row).show(menuButton, Side.BOTTOM, 0, 0);
                });
            }

            @Override
            protected void updateItem(Food food, boolean empty) {
                super.updateItem(food, empty);
                setText(null);
                setGraphic(empty || food == null ? null : menuButton);
            }
        });
        categoryFilter.setItems(FXCollections.observableArrayList(new CategoryChoice(null, "Tất cả danh mục")));
        categoryFilter.getSelectionModel().selectFirst();
        statusFilter.setItems(FXCollections.observableArrayList(STATUSES));
        statusFilter.getSelectionModel().selectFirst();
        searchDelay.setOnFinished(event -> loadFoods(requestSequence.get()));
        searchField.textProperty().addListener((observable, oldValue, newValue) -> invalidateAndScheduleSearch());
        categoryFilter.valueProperty().addListener((observable, oldValue, newValue) -> {
            if (!suppressFilterEvents) invalidateAndScheduleSearch();
        });
        statusFilter.valueProperty().addListener((observable, oldValue, newValue) -> invalidateAndScheduleSearch());
        viewRoot.sceneProperty().addListener((observable, oldScene, newScene) -> onSceneChanged(oldScene, newScene));
        refresh();
    }

    @FXML
    private void refresh() {
        searchDelay.stop();
        loadFoods(requestSequence.incrementAndGet());
    }

    private void loadFoods(long request) {
        if (disposed || operationInProgress) return;
        String query = searchField.getText();
        Long categoryId = selectedCategoryId();
        Boolean available = selectedAvailability();
        resultLabel.setText("Đang tải món ăn…");
        tablePlaceholder.setText("Đang tải món ăn…");
        refreshButton.setDisable(true);
        addButton.setDisable(true);
        foodTable.setDisable(true);
        AtomicReference<FoodLoad> loaded = new AtomicReference<>();
        UiTaskRunner.run(() -> {
            List<Category> categories = foods.findCategories();
            List<Food> rows = foods.search(query, categoryId, available);
            loaded.set(new FoodLoad(categories, rows));
        }, () -> {
            if (!isCurrent(request)) return;
            FoodLoad value = loaded.get();
            updateCategories(value.categories(), categoryId);
            foodTable.setItems(FXCollections.observableArrayList(value.rows()));
            tablePlaceholder.setText(emptyMessage(query, categoryId, available));
            resultLabel.setText(value.rows().size() + " món ăn");
            setOperationBusy(false);
        }, failure -> {
            if (!isCurrent(request)) return;
            setOperationBusy(false);
            foodTable.getItems().clear();
            resultLabel.setText(UiErrors.message(failure));
            tablePlaceholder.setText(UiErrors.message(failure));
            redirectIfSessionEnded(failure);
        });
    }

    @FXML
    private void addFood() {
        openForm(null);
    }

    private void openForm(Food food) {
        if (operationInProgress || disposed) return;
        try {
            navigator.openModal("/fxml/food-form.fxml", food == null ? "Thêm món ăn" : "Chỉnh sửa món ăn",
                    540, FoodFormController.class, controller -> {
                        if (food == null) controller.configureCreate(this::refresh);
                        else controller.configureEdit(food, this::refresh);
                    });
        } catch (IOException exception) {
            showError(exception);
        }
    }

    private ContextMenu buildMenu(Food food) {
        ContextMenu menu = new ContextMenu();
        MenuItem edit = new MenuItem("Chỉnh sửa");
        edit.setGraphic(IconFactory.create(IconFactory.Name.EDIT));
        edit.setOnAction(event -> openForm(food));
        MenuItem state = new MenuItem(food.available() ? "Ngừng bán" : "Kích hoạt lại");
        state.setGraphic(IconFactory.create(food.available() ? IconFactory.Name.DISABLE : IconFactory.Name.ACTIVATE));
        state.setOnAction(event -> confirmStatusChange(food));
        MenuItem delete = new MenuItem("Xóa vĩnh viễn");
        delete.setGraphic(IconFactory.create(IconFactory.Name.DELETE));
        delete.getStyleClass().add("danger-menu-item");
        delete.setOnAction(event -> confirmDelete(food));
        menu.getItems().addAll(edit, state, delete);
        return menu;
    }

    private void confirmStatusChange(Food food) {
        boolean starting = !food.available();
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle(starting ? "Kích hoạt món ăn" : "Ngừng bán món ăn");
        confirm.setHeaderText(starting ? "Kích hoạt lại “" + food.name() + "”?" : "Ngừng bán “" + food.name() + "”?");
        confirm.setContentText(starting
                ? "Món chỉ được kích hoạt khi danh mục đang hoạt động."
                : "Món vẫn được giữ trong dữ liệu và lịch sử đơn hàng.");
        UiDialogs.style(confirm, foodTable);
        if (confirm.showAndWait().filter(ButtonType.OK::equals).isEmpty()) return;
        runMutation(() -> {
            if (starting) foods.startSelling(food.id());
            else foods.stopSelling(food.id());
        }, starting ? "Món ăn đã được kích hoạt lại." : "Món ăn đã được ngừng bán.");
    }

    private void confirmDelete(Food food) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Xóa món ăn");
        confirm.setHeaderText("Xóa vĩnh viễn “" + food.name() + "”? ");
        confirm.setContentText("Chỉ xóa được món chưa có trong chi tiết đơn hàng. Nếu đã có lịch sử, hãy dùng Ngừng bán.");
        UiDialogs.style(confirm, foodTable);
        if (confirm.showAndWait().filter(ButtonType.OK::equals).isEmpty()) return;
        runMutation(() -> foods.delete(food.id()), "Món ăn đã được xóa.");
    }

    private void runMutation(UiTaskRunner.CheckedRunnable operation, String successMessage) {
        if (operationInProgress || disposed) return;
        operationInProgress = true;
        setOperationBusy(true);
        UiTaskRunner.run(operation, () -> {
            if (disposed) return;
            operationInProgress = false;
            setOperationBusy(false);
            showNotice(successMessage);
            refresh();
        }, failure -> {
            if (disposed) return;
            operationInProgress = false;
            setOperationBusy(false);
            if (!redirectIfSessionEnded(failure)) showError(failure);
            if (!disposed) refresh();
        });
    }

    private void invalidateAndScheduleSearch() {
        requestSequence.incrementAndGet();
        if (!disposed) searchDelay.playFromStart();
    }

    private void updateCategories(List<Category> categories, Long selectedId) {
        categoriesById.clear();
        List<CategoryChoice> choices = new java.util.ArrayList<>();
        choices.add(new CategoryChoice(null, "Tất cả danh mục"));
        for (Category category : categories) {
            categoriesById.put(category.id(), category);
            choices.add(new CategoryChoice(category.id(), category.name()
                    + (category.active() ? "" : " (Ngừng sử dụng)")));
        }
        suppressFilterEvents = true;
        try {
            categoryFilter.setItems(FXCollections.observableArrayList(choices));
            categoryFilter.getSelectionModel().select(choices.stream()
                    .filter(choice -> java.util.Objects.equals(choice.id(), selectedId)).findFirst().orElse(choices.get(0)));
        } finally {
            suppressFilterEvents = false;
        }
        foodTable.refresh();
    }

    private Long selectedCategoryId() {
        CategoryChoice selected = categoryFilter == null ? null : categoryFilter.getValue();
        return selected == null ? null : selected.id();
    }

    private Boolean selectedAvailability() {
        String selected = statusFilter == null ? null : statusFilter.getValue();
        return "Đang bán".equals(selected) ? Boolean.TRUE : "Ngừng bán".equals(selected) ? Boolean.FALSE : null;
    }

    private String categoryName(long categoryId) {
        Category category = categoriesById.get(categoryId);
        return category == null ? "Đang tải…" : category.name() + (category.active() ? "" : " (Ngừng sử dụng)");
    }

    private static NumberFormat createCurrencyFormat() {
        NumberFormat format = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("vi-VN"));
        format.setCurrency(Currency.getInstance("VND"));
        format.setMinimumFractionDigits(2);
        format.setMaximumFractionDigits(2);
        return format;
    }

    private static String emptyMessage(String query, Long categoryId, Boolean available) {
        if (query != null && !query.isBlank() || categoryId != null || available != null) {
            return "Không tìm thấy món ăn phù hợp";
        }
        return "Chưa có món ăn";
    }

    private boolean isCurrent(long request) {
        return !disposed && requestSequence.get() == request;
    }

    private void setOperationBusy(boolean busy) {
        refreshButton.setDisable(busy);
        addButton.setDisable(busy);
        searchField.setDisable(busy);
        categoryFilter.setDisable(busy);
        statusFilter.setDisable(busy);
        foodTable.setDisable(busy);
    }

    private void onSceneChanged(Scene oldScene, Scene newScene) {
        if (oldScene != null && newScene == null && wasAttached) {
            dispose();
            return;
        }
        if (newScene == null) return;
        wasAttached = true;
        newScene.windowProperty().addListener((observable, oldWindow, newWindow) -> watchWindow(oldWindow, newWindow));
        if (newScene.getWindow() != null) watchWindow(null, newScene.getWindow());
    }

    private void watchWindow(Window oldWindow, Window newWindow) {
        if (observedWindow != null && showingListener != null) observedWindow.showingProperty().removeListener(showingListener);
        observedWindow = newWindow;
        showingListener = newWindow == null ? null : (observable, wasShowing, showing) -> {
            if (!showing && wasAttached) dispose();
        };
        if (observedWindow != null) observedWindow.showingProperty().addListener(showingListener);
    }

    private void dispose() {
        if (disposed) return;
        disposed = true;
        requestSequence.incrementAndGet();
        searchDelay.stop();
    }

    private boolean redirectIfSessionEnded(Throwable failure) {
        if (hasSecurityFailure(failure) && !sessions.isAuthenticated()) {
            routeToAuthorizedScreen();
            return true;
        }
        return false;
    }

    private void routeToAuthorizedScreen() {
        try {
            if (sessions.isAuthenticated()) navigator.showApplication();
            else navigator.showLogin();
        } catch (IOException exception) {
            showError(exception);
        }
    }

    private static boolean hasSecurityFailure(Throwable failure) {
        for (Throwable current = failure; current != null; current = current.getCause()) {
            if (current instanceof SecurityException) return true;
        }
        return false;
    }

    private void showNotice(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message);
        alert.setTitle("Đã cập nhật");
        alert.setHeaderText(null);
        UiDialogs.style(alert, foodTable);
        alert.showAndWait();
    }

    private void showError(Throwable failure) {
        Alert alert = new Alert(Alert.AlertType.ERROR, UiErrors.message(failure));
        alert.setTitle("Không thể hoàn tất thao tác");
        alert.setHeaderText(null);
        UiDialogs.style(alert, foodTable);
        alert.showAndWait();
    }

    private record CategoryChoice(Long id, String label) {
        @Override public String toString() { return label; }
    }

    private record FoodLoad(List<Category> categories, List<Food> rows) { }
}
