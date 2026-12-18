package com.foodmanagement.ui.controller;

import com.foodmanagement.model.Category;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.service.CategoryService;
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
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/** Category list, filtering and row actions. */
public final class CategoriesController {
    private final CategoryService categories;
    private final ImageLoader imageLoader = new ImageLoader(new com.foodmanagement.service.ImageStorageService());
    private final SessionManager sessions;
    private final AppNavigator navigator;
    private final PauseTransition searchDelay = new PauseTransition(Duration.millis(250));
    private final AtomicLong requestSequence = new AtomicLong();
    private boolean operationInProgress;
    private boolean disposed;
    private boolean wasAttached;
    private Window observedWindow;
    private ChangeListener<Boolean> showingListener;

    @FXML private VBox viewRoot;
    @FXML private TextField searchField;
    @FXML private ComboBox<String> statusFilter;
    @FXML private TableView<Category> categoryTable;
    @FXML private TableColumn<Category, Number> idColumn;
    @FXML private TableColumn<Category, Category> imageColumn;
    @FXML private TableColumn<Category, String> nameColumn;
    @FXML private TableColumn<Category, String> descriptionColumn;
    @FXML private TableColumn<Category, String> statusColumn;
    @FXML private TableColumn<Category, Category> actionsColumn;
    @FXML private StackPane searchIconPlaceholder;
    @FXML private Button addButton;
    @FXML private Button refreshButton;
    @FXML private Label resultLabel;
    @FXML private Label tablePlaceholder;

    public CategoriesController(CategoryService categories, SessionManager sessions, AppNavigator navigator) {
        this.categories = categories;
        this.sessions = sessions;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        searchIconPlaceholder.getChildren().setAll(IconFactory.create(IconFactory.Name.SEARCH));
        addButton.setGraphic(IconFactory.create(IconFactory.Name.ADD));
        refreshButton.setGraphic(IconFactory.create(IconFactory.Name.REFRESH));
        categoryTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        idColumn.setCellValueFactory(cell -> new ReadOnlyLongWrapper(cell.getValue().id()));
        imageColumn.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue()));
        imageColumn.setCellFactory(column -> new TableCell<>() {
            private final ImageView image = new ImageView();
            { image.setFitWidth(48); image.setFitHeight(40); image.setPreserveRatio(true); image.setSmooth(true); }
            @Override protected void updateItem(Category category, boolean empty) {
                super.updateItem(category, empty);
                if (empty || category == null) { setGraphic(null); return; }
                image.setImage(imageLoader.loadCategory(category.id(), category.imagePath(), 48, 40));
                setGraphic(image);
                setText(null);
            }
        });
        nameColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().name()));
        descriptionColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                cell.getValue().description() == null ? "—" : cell.getValue().description()));
        statusColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                cell.getValue().active() ? "Đang hoạt động" : "Ngừng sử dụng"));
        statusColumn.setCellFactory(column -> new TableCell<>() {
            private final Circle indicator = new Circle(4);
            private final Label label = new Label();
            private final HBox status = new HBox(8, indicator, label);

            {
                status.getStyleClass().add("category-status");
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
                Category row = getTableRow() == null ? null : getTableRow().getItem();
                label.setText(item);
                indicator.getStyleClass().setAll("status-indicator",
                        row != null && row.active() ? "is-active" : "is-inactive");
                setText(null);
                setGraphic(status);
            }
        });
        descriptionColumn.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : item);
                setTooltip(!empty && item != null && !"—".equals(item) ? new Tooltip(item) : null);
            }
        });
        actionsColumn.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue()));
        actionsColumn.setCellFactory(column -> new TableCell<>() {
            private final Button menuButton = new Button();

            {
                menuButton.getStyleClass().add("icon-button");
                menuButton.setGraphic(IconFactory.create(IconFactory.Name.MORE));
                menuButton.setTooltip(new Tooltip("Thao tác với danh mục"));
                menuButton.setAccessibleText("Thao tác với danh mục trong hàng này");
                menuButton.setOnAction(event -> {
                    Category row = getItem();
                    if (row != null) buildMenu(row).show(menuButton, Side.BOTTOM, 0, 0);
                });
            }

            @Override
            protected void updateItem(Category category, boolean empty) {
                super.updateItem(category, empty);
                setText(null);
                setGraphic(empty || category == null ? null : menuButton);
            }
        });
        categoryTable.widthProperty().addListener((observable, oldWidth, width) ->
                descriptionColumn.setVisible(width.doubleValue() >= 620));

        statusFilter.setItems(FXCollections.observableArrayList("Tất cả", "Đang hoạt động", "Ngừng sử dụng"));
        statusFilter.getSelectionModel().selectFirst();
        searchDelay.setOnFinished(event -> loadCategories(requestSequence.get()));
        searchField.textProperty().addListener((observable, oldValue, newValue) -> invalidateAndScheduleSearch());
        statusFilter.valueProperty().addListener((observable, oldValue, newValue) -> invalidateAndScheduleSearch());
        viewRoot.sceneProperty().addListener((observable, oldScene, newScene) -> onSceneChanged(oldScene, newScene));
        refresh();
    }

    @FXML
    private void refresh() {
        searchDelay.stop();
        loadCategories(requestSequence.incrementAndGet());
    }

    @FXML
    private void addCategory() {
        openForm(null);
    }

    private void editCategory(Category category) {
        openForm(category);
    }

    private void openForm(Category category) {
        try {
            navigator.openModal("/fxml/category-form.fxml", category == null ? "Thêm danh mục" : "Chỉnh sửa danh mục",
                    480, CategoryFormController.class, controller -> {
                        if (category == null) controller.configureCreate(this::refresh);
                        else controller.configureEdit(category, this::refresh);
                    });
        } catch (IOException exception) {
            showError(exception);
        }
    }

    private ContextMenu buildMenu(Category category) {
        ContextMenu menu = new ContextMenu();
        MenuItem edit = new MenuItem("Chỉnh sửa");
        edit.setGraphic(IconFactory.create(IconFactory.Name.EDIT));
        edit.setOnAction(event -> editCategory(category));

        MenuItem state = new MenuItem(category.active() ? "Ngừng sử dụng" : "Kích hoạt lại");
        state.setGraphic(IconFactory.create(category.active()
                ? IconFactory.Name.DISABLE : IconFactory.Name.ACTIVATE));
        state.setOnAction(event -> confirmStatusChange(category));

        MenuItem delete = new MenuItem("Xóa vĩnh viễn");
        delete.setGraphic(IconFactory.create(IconFactory.Name.DELETE));
        delete.getStyleClass().add("danger-menu-item");
        delete.setOnAction(event -> confirmDelete(category));
        menu.getItems().addAll(edit, state, delete);
        return menu;
    }

    private void confirmStatusChange(Category category) {
        boolean activating = !category.active();
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle(activating ? "Kích hoạt danh mục" : "Ngừng sử dụng danh mục");
        confirm.setHeaderText(activating ? "Kích hoạt lại danh mục này?" : "Ngừng sử dụng danh mục này?");
        confirm.setContentText(activating
                ? "Danh mục sẽ được dùng trở lại để phân loại món ăn."
                : "Danh mục chỉ được ngừng sử dụng khi không còn món đang bán. Trạng thái món ăn không thay đổi.");
        UiDialogs.style(confirm, categoryTable);
        if (confirm.showAndWait().filter(ButtonType.OK::equals).isEmpty()) return;
        runMutation(() -> {
            if (activating) categories.activate(category.id());
            else categories.deactivate(category.id());
        }, activating ? "Danh mục đã được kích hoạt lại." : "Danh mục đã được ngừng sử dụng.");
    }

    private void confirmDelete(Category category) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Xóa danh mục");
        confirm.setHeaderText("Xóa vĩnh viễn “" + category.name() + "”?");
        confirm.setContentText("Không thể hoàn tác. Chỉ xóa được khi không có món ăn nào tham chiếu danh mục này.");
        UiDialogs.style(confirm, categoryTable);
        if (confirm.showAndWait().filter(ButtonType.OK::equals).isEmpty()) return;
        runMutation(() -> categories.delete(category.id()), "Danh mục đã được xóa.");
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
        searchDelay.playFromStart();
    }

    private void loadCategories(long request) {
        if (disposed || operationInProgress) return;
        String query = searchField.getText();
        Boolean active = "Đang hoạt động".equals(statusFilter.getValue()) ? Boolean.TRUE
                : "Ngừng sử dụng".equals(statusFilter.getValue()) ? Boolean.FALSE : null;
        resultLabel.setText("Đang tải danh mục…");
        tablePlaceholder.setText("Đang tải danh mục…");
        refreshButton.setDisable(true);
        addButton.setDisable(true);
        categoryTable.setDisable(true);
        AtomicReference<List<Category>> loadedRows = new AtomicReference<>();
        UiTaskRunner.run(() -> loadedRows.set(categories.search(query, active)), () -> {
            if (!isCurrent(request)) return;
            List<Category> rows = loadedRows.get();
            categoryTable.setItems(FXCollections.observableArrayList(rows));
            tablePlaceholder.setText(emptyMessage(query, active));
            resultLabel.setText(rows.size() + " danh mục");
            setOperationBusy(false);
        }, failure -> {
            if (!isCurrent(request)) return;
            setOperationBusy(false);
            categoryTable.getItems().clear();
            resultLabel.setText(UiErrors.message(failure));
            tablePlaceholder.setText(UiErrors.message(failure));
            redirectIfSessionEnded(failure);
        });
    }

    private static String emptyMessage(String query, Boolean active) {
        if (query != null && !query.isBlank() || active != null) return "Không tìm thấy danh mục phù hợp";
        return "Chưa có danh mục";
    }

    private boolean isCurrent(long request) {
        return !disposed && requestSequence.get() == request;
    }

    private void setOperationBusy(boolean busy) {
        refreshButton.setDisable(busy);
        addButton.setDisable(busy);
        categoryTable.setDisable(busy);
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
        if (observedWindow != null && showingListener != null) {
            observedWindow.showingProperty().removeListener(showingListener);
        }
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
            try {
                navigator.showLogin();
            } catch (IOException exception) {
                showError(exception);
            }
            return true;
        }
        return false;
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
        UiDialogs.style(alert, categoryTable);
        alert.showAndWait();
    }

    private void showError(Throwable failure) {
        Alert alert = new Alert(Alert.AlertType.ERROR, UiErrors.message(failure));
        alert.setTitle("Không thể hoàn tất thao tác");
        alert.setHeaderText(null);
        UiDialogs.style(alert, categoryTable);
        alert.showAndWait();
    }
}
