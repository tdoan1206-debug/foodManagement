package com.foodmanagement.ui.controller;

import com.foodmanagement.model.RestaurantTable;
import com.foodmanagement.model.RestaurantTableStatus;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.service.RestaurantTableService;
import com.foodmanagement.ui.AppNavigator;
import com.foodmanagement.ui.IconFactory;
import com.foodmanagement.ui.UiDialogs;
import com.foodmanagement.ui.UiErrors;
import com.foodmanagement.ui.UiTaskRunner;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;

import java.text.Normalizer;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/** Read-only board for monitoring restaurant table service status. */
public final class RestaurantTablesController {
    private static final List<String> STATUS_FILTERS = List.of(
            "Tất cả trạng thái", "Còn trống", "Đang phục vụ", "Ngừng hoạt động");

    private final RestaurantTableService tables;
    private final SessionManager sessions;
    private final AppNavigator navigator;
    private final AtomicLong requestSequence = new AtomicLong();
    private List<RestaurantTable> allTables = List.of();
    private boolean disposed;
    private boolean hasLoadedData;
    private boolean operationInProgress;

    @FXML private VBox viewRoot;
    @FXML private TextField searchField;
    @FXML private ComboBox<String> statusFilter;
    @FXML private Button refreshButton;
    @FXML private Button retryButton;
    @FXML private Button addButton;
    @FXML private StackPane searchIconPlaceholder;
    @FXML private StackPane warningIconPlaceholder;
    @FXML private Label totalCountLabel;
    @FXML private Label availableCountLabel;
    @FXML private Label occupiedCountLabel;
    @FXML private Label inactiveCountLabel;
    @FXML private Label resultLabel;
    @FXML private Label emptyStateLabel;
    @FXML private Label errorMessageLabel;
    @FXML private VBox loadingStateBox;
    @FXML private VBox emptyStateBox;
    @FXML private VBox errorStateBox;
    @FXML private VBox emptyDataStateBox;
    @FXML private StackPane resultsHost;
    @FXML private TilePane tableTiles;
    @FXML private HBox inconsistencyBanner;
    @FXML private Label inconsistencyMessageLabel;

    public RestaurantTablesController(RestaurantTableService tables, SessionManager sessions, AppNavigator navigator) {
        this.tables = tables;
        this.sessions = sessions;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        if (!viewRoot.getStyleClass().contains("root")) viewRoot.getStyleClass().add("root");
        searchIconPlaceholder.getChildren().setAll(IconFactory.create(IconFactory.Name.SEARCH));
        warningIconPlaceholder.getChildren().setAll(IconFactory.create(IconFactory.Name.WARNING));
        refreshButton.setGraphic(IconFactory.create(IconFactory.Name.REFRESH));
        retryButton.setGraphic(IconFactory.create(IconFactory.Name.REFRESH));
        addButton.setGraphic(IconFactory.create(IconFactory.Name.ADD));
        boolean admin = sessions.requireSession().role() == RoleCode.ADMIN;
        addButton.setVisible(admin);
        addButton.setManaged(admin);
        HBox searchBox = (HBox) searchIconPlaceholder.getParent();
        searchField.focusedProperty().addListener((observable, wasFocused, focused) -> {
            if (focused) {
                if (!searchBox.getStyleClass().contains("search-box-focused")) {
                    searchBox.getStyleClass().add("search-box-focused");
                }
            } else {
                searchBox.getStyleClass().remove("search-box-focused");
            }
        });
        statusFilter.setItems(FXCollections.observableArrayList(STATUS_FILTERS));
        statusFilter.getSelectionModel().selectFirst();
        searchField.textProperty().addListener((observable, oldValue, newValue) -> showFilteredTables());
        statusFilter.valueProperty().addListener((observable, oldValue, newValue) -> showFilteredTables());
        viewRoot.sceneProperty().addListener((observable, oldScene, newScene) -> {
            if (oldScene != null && newScene == null) dispose();
        });
        setCountsUnknown();
        showLoading();
        refresh();
    }

    @FXML
    private void refresh() {
        if (disposed) return;
        long request = requestSequence.incrementAndGet();
        hasLoadedData = false;
        showLoading();
        setCountsUnknown();
        AtomicReference<List<RestaurantTable>> loaded = new AtomicReference<>();
        UiTaskRunner.run(() -> loaded.set(List.copyOf(tables.findAll())), () -> {
            if (!isCurrent(request)) return;
            allTables = loaded.get();
            hasLoadedData = true;
            updateOverview();
            showFilteredTables();
        }, failure -> {
            if (!isCurrent(request)) return;
            allTables = List.of();
            hasLoadedData = false;
            setCountsUnknown();
            resultLabel.setText("Không tải được danh sách bàn");
            errorMessageLabel.setText(UiErrors.message(failure));
            showOnly(errorStateBox);
        });
    }

    private void showFilteredTables() {
        if (tableTiles == null || disposed || !hasLoadedData) return;
        String query = fold(searchField.getText());
        RestaurantTableStatus selectedStatus = selectedStatus();
        List<RestaurantTable> visible = new ArrayList<>();
        for (RestaurantTable table : allTables) {
            if (selectedStatus != null && table.serviceStatus() != selectedStatus) continue;
            if (!query.isEmpty() && !fold(table.name()).contains(query)) continue;
            visible.add(table);
        }
        tableTiles.getChildren().setAll(visible.stream().map(this::createTableCard).toList());
        resultLabel.setText("Hiển thị " + visible.size() + " trên " + allTables.size() + " bàn");
        if (allTables.isEmpty()) {
            emptyStateLabel.setText("Chưa có bàn");
            showOnly(emptyDataStateBox);
        } else if (visible.isEmpty()) {
            emptyStateLabel.setText("Không tìm thấy bàn phù hợp");
            showOnly(emptyStateBox);
        } else {
            showOnly(resultsHost);
        }
    }

    private void updateOverview() {
        long available = allTables.stream()
                .filter(table -> table.serviceStatus() == RestaurantTableStatus.AVAILABLE).count();
        long occupied = allTables.stream()
                .filter(table -> table.serviceStatus() == RestaurantTableStatus.OCCUPIED).count();
        long inactive = allTables.stream()
                .filter(table -> table.serviceStatus() == RestaurantTableStatus.INACTIVE).count();
        long inconsistent = allTables.stream().filter(RestaurantTable::hasInactiveOpenOrder).count();
        totalCountLabel.setText(Integer.toString(allTables.size()));
        availableCountLabel.setText(Long.toString(available));
        occupiedCountLabel.setText(Long.toString(occupied));
        inactiveCountLabel.setText(Long.toString(inactive));
        inconsistencyBanner.setVisible(inconsistent > 0);
        inconsistencyBanner.setManaged(inconsistent > 0);
        inconsistencyMessageLabel.setText(inconsistent + " bàn ngừng hoạt động vẫn có đơn OPEN");
    }

    @FXML
    private void addTable() {
        if (!isAdmin() || operationInProgress) return;
        try {
            navigator.openModal("/fxml/restaurant-table-form.fxml", "Thêm bàn", 500,
                    RestaurantTableFormController.class,
                    controller -> controller.configureCreate(() -> afterSaved("Bàn đã được tạo.")));
        } catch (IOException | SecurityException exception) {
            showError(exception);
        }
    }

    private VBox createTableCard(RestaurantTable table) {
        RestaurantTableStatus status = table.serviceStatus();
        String statusText = statusText(status);
        VBox card = new VBox(8);
        card.setId("restaurant-table-" + table.id());
        card.getStyleClass().addAll("restaurant-table-card", "table-card-" + status.name().toLowerCase(Locale.ROOT));
        card.setAccessibleText(table.name() + ", sức chứa " + table.capacity() + " người, " + statusText);

        HBox heading = new HBox(8);
        heading.getStyleClass().add("restaurant-table-heading");
        heading.setMinHeight(32);
        heading.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        Label name = new Label(table.name());
        name.setGraphic(IconFactory.create(IconFactory.Name.TABLES));
        name.setGraphicTextGap(8);
        name.getStyleClass().add("restaurant-table-name");
        name.setMinWidth(0);
        name.setMaxWidth(Double.MAX_VALUE);
        name.setWrapText(true);
        HBox.setHgrow(name, javafx.scene.layout.Priority.ALWAYS);
        heading.getChildren().add(name);
        if (isAdmin()) heading.getChildren().add(createActionsMenu(table));

        HBox statusRow = new HBox(8);
        statusRow.getStyleClass().add("restaurant-table-status");
        Circle indicator = new Circle(4);
        indicator.getStyleClass().addAll("table-status-dot", "table-status-dot-" + status.name().toLowerCase(Locale.ROOT));
        Label statusLabel = new Label(statusText);
        statusLabel.getStyleClass().addAll("table-status-label", "table-status-label-"
                + status.name().toLowerCase(Locale.ROOT));
        statusRow.getChildren().addAll(indicator, statusLabel);

        Label capacity = new Label("Sức chứa: " + table.capacity() + " người");
        capacity.getStyleClass().add("restaurant-table-meta");

        Label note = new Label(table.note() == null || table.note().isBlank() ? "" : table.note());
        note.getStyleClass().add("restaurant-table-note");
        note.setWrapText(true);
        if (table.note() != null && !table.note().isBlank()) note.setTooltip(new Tooltip(table.note()));
        note.setVisible(table.note() != null && !table.note().isBlank());
        note.setManaged(note.isVisible());

        HBox warning = new HBox(6);
        warning.getStyleClass().add("restaurant-table-warning");
        if (table.hasInactiveOpenOrder()) {
            warning.getChildren().addAll(IconFactory.create(IconFactory.Name.WARNING),
                    new Label("Còn đơn OPEN"));
        }
        warning.setVisible(table.hasInactiveOpenOrder());
        warning.setManaged(table.hasInactiveOpenOrder());
        card.getChildren().addAll(heading, statusRow, capacity, note, warning);
        return card;
    }

    private MenuButton createActionsMenu(RestaurantTable table) {
        MenuButton menu = new MenuButton();
        menu.setId("table-actions-" + table.id());
        menu.setGraphic(IconFactory.create(IconFactory.Name.MORE));
        menu.setTooltip(new Tooltip("Thao tác với " + table.name()));
        menu.setAccessibleText("Thao tác quản lý bàn " + table.name());
        menu.getStyleClass().add("table-actions-menu");
        if (table.hasInactiveOpenOrder()) {
            menu.setDisable(true);
            menu.setTooltip(new Tooltip("Không thể thay đổi bàn: dữ liệu đang bất nhất vì còn đơn OPEN."));
            menu.getItems().add(disabledItem("Cần kiểm tra đơn OPEN"));
            return menu;
        }

        MenuItem edit = new MenuItem("Chỉnh sửa thông tin", IconFactory.create(IconFactory.Name.EDIT));
        edit.setOnAction(event -> editTable(table));
        menu.getItems().add(edit);

        if (table.active()) {
            String deactivateText = table.hasOpenOrder()
                    ? "Ngừng sử dụng (đang có đơn OPEN)" : "Ngừng sử dụng";
            MenuItem deactivate = new MenuItem(deactivateText,
                    IconFactory.create(IconFactory.Name.DISABLE));
            deactivate.setDisable(table.hasOpenOrder());
            deactivate.setOnAction(event -> confirmAndRun(table, "ngừng sử dụng",
                    "Bàn sẽ ngừng nhận phục vụ. Lịch sử đơn hàng sẽ được giữ nguyên.",
                    () -> tables.deactivate(table.id())));
            menu.getItems().add(deactivate);
        } else {
            MenuItem activate = new MenuItem("Kích hoạt lại", IconFactory.create(IconFactory.Name.ACTIVATE));
            activate.setOnAction(event -> confirmAndRun(table, "kích hoạt lại",
                    "Bàn sẽ xuất hiện lại trong danh sách bàn đang hoạt động.",
                    () -> tables.activate(table.id())));
            menu.getItems().add(activate);
        }

        menu.getItems().add(new SeparatorMenuItem());
        String deleteText = table.hasOpenOrder() ? "Xóa (đang có đơn OPEN)" : "Xóa bàn";
        MenuItem delete = new MenuItem(deleteText, IconFactory.create(IconFactory.Name.DELETE));
        delete.getStyleClass().add("danger-menu-item");
        delete.setDisable(table.hasOpenOrder());
        delete.setOnAction(event -> confirmAndRun(table, "xóa",
                "Chỉ bàn chưa từng được đơn hàng tham chiếu mới có thể xóa. Bàn có lịch sử đơn sẽ được giữ lại.",
                () -> tables.delete(table.id())));
        menu.getItems().add(delete);
        return menu;
    }

    private void editTable(RestaurantTable table) {
        if (!isAdmin() || operationInProgress || table.hasInactiveOpenOrder()) return;
        try {
            navigator.openModal("/fxml/restaurant-table-form.fxml", "Chỉnh sửa bàn", 500,
                    RestaurantTableFormController.class,
                    controller -> controller.configureEdit(table, () -> afterSaved("Thông tin bàn đã được cập nhật.")));
        } catch (IOException | SecurityException exception) {
            showError(exception);
        }
    }

    private MenuItem disabledItem(String text) {
        MenuItem item = new MenuItem(text, IconFactory.create(IconFactory.Name.WARNING));
        item.setDisable(true);
        return item;
    }

    private void confirmAndRun(RestaurantTable table, String action, String details,
                               UiTaskRunner.CheckedRunnable operation) {
        if (!isAdmin() || operationInProgress) return;
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION);
        confirmation.setTitle("Xác nhận " + action + " bàn");
        confirmation.setHeaderText("Bạn muốn " + action + " “" + table.name() + "”?");
        confirmation.setContentText(details);
        confirmation.getButtonTypes().setAll(ButtonType.OK, ButtonType.CANCEL);
        UiDialogs.style(confirmation, viewRoot);
        if (confirmation.showAndWait().filter(ButtonType.OK::equals).isEmpty()) return;

        runTableOperation(operation, switch (action) {
            case "ngừng sử dụng" -> "Bàn đã ngừng sử dụng.";
            case "kích hoạt lại" -> "Bàn đã được kích hoạt lại.";
            default -> "Bàn đã được xóa.";
        });
    }

    private void runTableOperation(UiTaskRunner.CheckedRunnable operation, String successMessage) {
        if (!isAdmin() || operationInProgress) return;
        setOperationInProgress(true);
        UiTaskRunner.run(operation, () -> {
            setOperationInProgress(false);
            showNotice(successMessage);
            refresh();
        }, failure -> {
            setOperationInProgress(false);
            if (isSessionExpired(failure)) {
                try {
                    navigator.showLogin();
                } catch (IOException exception) {
                    showError(exception);
                }
                return;
            }
            showError(failure);
            refresh();
        });
    }

    private void afterSaved(String successMessage) {
        showNotice(successMessage);
        refresh();
    }

    private void setOperationInProgress(boolean value) {
        operationInProgress = value;
        addButton.setDisable(value);
        refreshButton.setDisable(value);
        retryButton.setDisable(value);
        searchField.setDisable(value);
        statusFilter.setDisable(value);
        tableTiles.setDisable(value);
    }

    private boolean isAdmin() {
        return sessions.current().map(session -> session.role() == RoleCode.ADMIN).orElse(false);
    }

    private static boolean isSessionExpired(Throwable failure) {
        for (Throwable current = failure; current != null; current = current.getCause()) {
            if (current instanceof SecurityException) return true;
        }
        return false;
    }

    private void showNotice(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK);
        alert.setTitle("Quản lý bàn");
        alert.setHeaderText(null);
        UiDialogs.style(alert, viewRoot);
        alert.showAndWait();
    }

    private void showError(Throwable failure) {
        Alert alert = new Alert(Alert.AlertType.ERROR, UiErrors.message(failure), ButtonType.OK);
        alert.setTitle("Không thể cập nhật bàn");
        alert.setHeaderText(null);
        UiDialogs.style(alert, viewRoot);
        alert.showAndWait();
    }

    private RestaurantTableStatus selectedStatus() {
        return switch (statusFilter.getValue() == null ? STATUS_FILTERS.getFirst() : statusFilter.getValue()) {
            case "Còn trống" -> RestaurantTableStatus.AVAILABLE;
            case "Đang phục vụ" -> RestaurantTableStatus.OCCUPIED;
            case "Ngừng hoạt động" -> RestaurantTableStatus.INACTIVE;
            default -> null;
        };
    }

    private void setCountsUnknown() {
        totalCountLabel.setText("—");
        availableCountLabel.setText("—");
        occupiedCountLabel.setText("—");
        inactiveCountLabel.setText("—");
        inconsistencyBanner.setVisible(false);
        inconsistencyBanner.setManaged(false);
    }

    private void showLoading() {
        resultLabel.setText("Đang tải danh sách bàn…");
        showOnly(loadingStateBox);
    }

    private void showOnly(Node visibleNode) {
        for (Node node : List.of(resultsHost, loadingStateBox, emptyStateBox, emptyDataStateBox, errorStateBox)) {
            boolean visible = node == visibleNode;
            node.setVisible(visible);
            node.setManaged(visible);
        }
    }

    private boolean isCurrent(long request) {
        return !disposed && requestSequence.get() == request;
    }

    private void dispose() {
        if (disposed) return;
        disposed = true;
        requestSequence.incrementAndGet();
    }

    private static String statusText(RestaurantTableStatus status) {
        return switch (status) {
            case AVAILABLE -> "Còn trống";
            case OCCUPIED -> "Đang phục vụ";
            case INACTIVE -> "Ngừng hoạt động";
        };
    }

    private static String fold(String value) {
        if (value == null || value.isBlank()) return "";
        String normalized = Normalizer.normalize(value.strip().toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replace('đ', 'd');
        StringBuilder folded = new StringBuilder(normalized.length());
        normalized.codePoints().filter(codePoint -> Character.getType(codePoint) != Character.NON_SPACING_MARK)
                .forEach(folded::appendCodePoint);
        return folded.toString();
    }
}
