package com.foodmanagement.ui.controller;

import com.foodmanagement.model.Promotion;
import com.foodmanagement.model.PromotionCatalogSnapshot;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.service.PromotionService;
import com.foodmanagement.ui.AppNavigator;
import com.foodmanagement.ui.IconFactory;
import com.foodmanagement.ui.UiDialogs;
import com.foodmanagement.ui.UiErrors;
import com.foodmanagement.ui.UiTaskRunner;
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
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.stage.Window;

import java.io.IOException;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/** Promotion administration list, filters and row actions. */
public final class PromotionsController {
    private static final List<String> STATUS_FILTERS = List.of("Tất cả", "Đang bật", "Đã tắt");
    private static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter COMPACT_DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    private final PromotionService promotions;
    private final SessionManager sessions;
    private final AppNavigator navigator;
    private final AtomicLong requestSequence = new AtomicLong();
    private List<Promotion> allPromotions = List.of();
    private LocalDateTime promotionReferenceTime;
    private boolean hasLoadedData;
    private boolean operationInProgress;
    private boolean disposed;
    private boolean wasAttached;
    private boolean compactDateTime;

    @FXML private VBox viewRoot;
    @FXML private TextField searchField;
    @FXML private ComboBox<String> statusFilter;
    @FXML private TableView<Promotion> promotionTable;
    @FXML private TableColumn<Promotion, String> nameColumn;
    @FXML private TableColumn<Promotion, BigDecimal> discountColumn;
    @FXML private TableColumn<Promotion, LocalDateTime> startsAtColumn;
    @FXML private TableColumn<Promotion, LocalDateTime> endsAtColumn;
    @FXML private TableColumn<Promotion, Boolean> activeColumn;
    @FXML private TableColumn<Promotion, String> effectColumn;
    @FXML private TableColumn<Promotion, Promotion> actionsColumn;
    @FXML private StackPane searchIconPlaceholder;
    @FXML private StackPane resultsHost;
    @FXML private VBox loadingStateBox;
    @FXML private VBox emptyStateBox;
    @FXML private VBox errorStateBox;
    @FXML private Label emptyStateLabel;
    @FXML private Label emptyStateHint;
    @FXML private Label errorMessageLabel;
    @FXML private Label resultLabel;
    @FXML private Button addButton;
    @FXML private Button refreshButton;
    @FXML private Button retryButton;

    public PromotionsController(PromotionService promotions, SessionManager sessions, AppNavigator navigator) {
        this.promotions = promotions;
        this.sessions = sessions;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        if (sessions.requireSession().role() != RoleCode.ADMIN) {
            throw new SecurityException("Bạn không có quyền quản lý khuyến mại.");
        }
        searchIconPlaceholder.getChildren().setAll(IconFactory.create(IconFactory.Name.SEARCH));
        addButton.setGraphic(IconFactory.create(IconFactory.Name.ADD));
        refreshButton.setGraphic(IconFactory.create(IconFactory.Name.REFRESH));
        retryButton.setGraphic(IconFactory.create(IconFactory.Name.REFRESH));
        promotionTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        nameColumn.setCellValueFactory(cell -> new javafx.beans.property.ReadOnlyStringWrapper(
                cell.getValue().name()));
        discountColumn.setCellValueFactory(cell -> new javafx.beans.property.ReadOnlyObjectWrapper<>(
                cell.getValue().discountPercent()));
        startsAtColumn.setCellValueFactory(cell -> new javafx.beans.property.ReadOnlyObjectWrapper<>(
                cell.getValue().startsAt()));
        endsAtColumn.setCellValueFactory(cell -> new javafx.beans.property.ReadOnlyObjectWrapper<>(
                cell.getValue().endsAt()));
        activeColumn.setCellValueFactory(cell -> new javafx.beans.property.ReadOnlyObjectWrapper<>(
                cell.getValue().active()));
        effectColumn.setCellValueFactory(cell -> new javafx.beans.property.ReadOnlyStringWrapper(
                effectLabel(cell.getValue(), currentPromotionTime())));
        actionsColumn.setCellValueFactory(cell -> new javafx.beans.property.ReadOnlyObjectWrapper<>(
                cell.getValue()));
        configureCells();
        promotionTable.widthProperty().addListener((observable, oldWidth, newWidth) -> {
            boolean compact = newWidth.doubleValue() < 820;
            if (compactDateTime != compact) {
                compactDateTime = compact;
                promotionTable.refresh();
            }
        });
        statusFilter.setItems(FXCollections.observableArrayList(STATUS_FILTERS));
        statusFilter.getSelectionModel().selectFirst();
        searchField.textProperty().addListener((observable, oldValue, newValue) -> showFilteredPromotions());
        statusFilter.valueProperty().addListener((observable, oldValue, newValue) -> showFilteredPromotions());
        viewRoot.sceneProperty().addListener((observable, oldScene, newScene) -> onSceneChanged(oldScene, newScene));
        showLoading();
        refresh();
    }

    private void configureCells() {
        discountColumn.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(BigDecimal value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty || value == null ? null : formatDiscount(value));
                setTooltip(!empty && value != null ? new Tooltip(formatDiscount(value)) : null);
            }
        });
        startsAtColumn.setCellFactory(column -> dateTimeCell());
        endsAtColumn.setCellFactory(column -> dateTimeCell());
        activeColumn.setCellFactory(column -> new TableCell<>() {
            private final Circle dot = new Circle(4);
            private final Label label = new Label();
            private final HBox state = new HBox(8, dot, label);

            {
                state.getStyleClass().add("promotion-state-cell");
                setGraphic(state);
            }

            @Override
            protected void updateItem(Boolean active, boolean empty) {
                super.updateItem(active, empty);
                if (empty || active == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                label.setText(active ? "Bật" : "Tắt");
                label.setTooltip(new Tooltip(active ? "Đang bật" : "Đã tắt"));
                dot.getStyleClass().setAll("promotion-state-dot",
                        active ? "promotion-state-dot-on" : "promotion-state-dot-off");
                setText(null);
                setGraphic(state);
            }
        });
        effectColumn.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String effect, boolean empty) {
                super.updateItem(effect, empty);
                setText(empty ? null : effect);
                getStyleClass().removeAll("promotion-effect-live", "promotion-effect-pending",
                        "promotion-effect-ended", "promotion-effect-off");
                if (!empty && effect != null) getStyleClass().add(effectStyle(effect));
                setTooltip(!empty && effect != null ? new Tooltip(effect) : null);
            }
        });
        nameColumn.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String name, boolean empty) {
                super.updateItem(name, empty);
                setText(empty ? null : name);
                setTooltip(!empty && name != null ? new Tooltip(name) : null);
            }
        });
        actionsColumn.setCellFactory(column -> new TableCell<>() {
            private final Button menuButton = new Button();

            {
                menuButton.getStyleClass().add("icon-button");
                menuButton.setGraphic(IconFactory.create(IconFactory.Name.MORE));
                menuButton.setTooltip(new Tooltip("Thao tác với khuyến mại"));
                menuButton.setAccessibleText("Thao tác với khuyến mại trong hàng này");
                menuButton.setOnAction(event -> {
                    Promotion row = getItem();
                    if (row != null) buildMenu(row).show(menuButton, Side.BOTTOM, 0, 0);
                });
            }

            @Override
            protected void updateItem(Promotion promotion, boolean empty) {
                super.updateItem(promotion, empty);
                setText(null);
                setGraphic(empty || promotion == null ? null : menuButton);
            }
        });
    }

    private TableCell<Promotion, LocalDateTime> dateTimeCell() {
        return new TableCell<>() {
            @Override
            protected void updateItem(LocalDateTime value, boolean empty) {
                super.updateItem(value, empty);
                DateTimeFormatter displayFormat = compactDateTime ? COMPACT_DATE_TIME_FORMAT : DATE_TIME_FORMAT;
                setText(empty || value == null ? null : displayFormat.format(value));
                setTooltip(!empty && value != null ? new Tooltip(DATE_TIME_FORMAT.format(value)) : null);
            }
        };
    }

    @FXML
    private void refresh() {
        if (disposed) return;
        long request = requestSequence.incrementAndGet();
        hasLoadedData = false;
        setControlsBusy(true);
        resultLabel.setText("Đang tải danh sách khuyến mại…");
        showLoading();
        AtomicReference<PromotionCatalogSnapshot> loaded = new AtomicReference<>();
        UiTaskRunner.run(() -> loaded.set(promotions.findAllSnapshot()), () -> {
            if (!isCurrent(request)) return;
            allPromotions = loaded.get().promotions();
            promotionReferenceTime = loaded.get().referenceTime();
            hasLoadedData = true;
            setControlsBusy(operationInProgress);
            showFilteredPromotions();
        }, failure -> {
            if (!isCurrent(request)) return;
            allPromotions = List.of();
            hasLoadedData = false;
            setControlsBusy(false);
            resultLabel.setText("Không tải được danh sách khuyến mại");
            errorMessageLabel.setText(UiErrors.message(failure));
            promotionTable.setDisable(true);
            showOnly(errorStateBox);
            redirectIfSessionEnded(failure);
        });
    }

    private void showFilteredPromotions() {
        if (promotionTable == null || disposed || !hasLoadedData) return;
        String query = fold(searchField.getText());
        Boolean active = "Đang bật".equals(statusFilter.getValue()) ? Boolean.TRUE
                : "Đã tắt".equals(statusFilter.getValue()) ? Boolean.FALSE : null;
        LocalDateTime now = currentPromotionTime();
        List<Promotion> visible = allPromotions.stream()
                .filter(promotion -> active == null || promotion.active() == active)
                .filter(promotion -> query.isEmpty() || fold(promotion.name()).contains(query))
                .toList();
        effectColumn.setCellValueFactory(cell -> new javafx.beans.property.ReadOnlyStringWrapper(
                effectLabel(cell.getValue(), now)));
        promotionTable.setItems(FXCollections.observableArrayList(visible));
        promotionTable.refresh();
        resultLabel.setText(visible.size() + " / " + allPromotions.size() + " khuyến mại");
        setControlsBusy(operationInProgress);
        if (allPromotions.isEmpty()) {
            emptyStateLabel.setText("Chưa có khuyến mại");
            emptyStateHint.setText("Thêm khuyến mại để quản lý mức giảm và thời hạn áp dụng.");
            showOnly(emptyStateBox);
        } else if (visible.isEmpty()) {
            emptyStateLabel.setText("Không tìm thấy khuyến mại phù hợp");
            emptyStateHint.setText("Thử thay đổi từ khóa hoặc trạng thái kích hoạt.");
            showOnly(emptyStateBox);
        } else {
            showOnly(null);
        }
        // Refreshing the table recalculates the time-based status without storing it in MySQL.
    }

    @FXML
    private void addPromotion() {
        openForm(null);
    }

    private void editPromotion(Promotion promotion) {
        openForm(promotion);
    }

    private void openForm(Promotion promotion) {
        try {
            navigator.openModal("/fxml/promotion-form.fxml",
                    promotion == null ? "Thêm khuyến mại" : "Chỉnh sửa khuyến mại", 520,
                    PromotionFormController.class, controller -> {
                        if (promotion == null) controller.configureCreate(this::refresh);
                        else controller.configureEdit(promotion.id(), this::refresh);
                    });
        } catch (IOException exception) {
            showError(exception);
        }
    }

    private ContextMenu buildMenu(Promotion promotion) {
        ContextMenu menu = new ContextMenu();
        MenuItem edit = new MenuItem("Chỉnh sửa");
        edit.setGraphic(IconFactory.create(IconFactory.Name.EDIT));
        edit.setOnAction(event -> editPromotion(promotion));
        MenuItem activation = new MenuItem(promotion.active() ? "Vô hiệu hóa" : "Kích hoạt");
        activation.setGraphic(IconFactory.create(promotion.active()
                ? IconFactory.Name.DISABLE : IconFactory.Name.ACTIVATE));
        activation.setOnAction(event -> confirmActivationChange(promotion));
        MenuItem delete = new MenuItem("Xóa khuyến mại");
        delete.setGraphic(IconFactory.create(IconFactory.Name.DELETE));
        delete.getStyleClass().add("danger-menu-item");
        delete.setOnAction(event -> confirmDelete(promotion));
        menu.getItems().addAll(edit, activation, new javafx.scene.control.SeparatorMenuItem(), delete);
        return menu;
    }

    private void confirmActivationChange(Promotion promotion) {
        boolean activating = !promotion.active();
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle(activating ? "Kích hoạt khuyến mại" : "Vô hiệu hóa khuyến mại");
        confirm.setHeaderText(activating ? "Kích hoạt chương trình " + promotion.name() + "?"
                : "Vô hiệu hóa chương trình " + promotion.name() + "?");
        confirm.setContentText(activating
                ? "Khuyến mại chỉ có hiệu lực trong khoảng thời gian đã thiết lập."
                : "Liên kết hiện có với món ăn được giữ nguyên; khuyến mại sẽ không còn hiệu lực.");
        UiDialogs.style(confirm, promotionTable);
        if (confirm.showAndWait().filter(ButtonType.OK::equals).isEmpty()) return;
        runMutation(() -> promotions.setActive(promotion.id(), activating),
                activating ? "Khuyến mại đã được kích hoạt." : "Khuyến mại đã được vô hiệu hóa.");
    }

    private void confirmDelete(Promotion promotion) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Xóa khuyến mại");
        confirm.setHeaderText("Xóa vĩnh viễn chương trình " + promotion.name() + "?");
        confirm.setContentText("Chỉ xóa được khi không có món ăn tham chiếu. Không thể hoàn tác.");
        UiDialogs.style(confirm, promotionTable);
        if (confirm.showAndWait().filter(ButtonType.OK::equals).isEmpty()) return;
        runMutation(() -> promotions.delete(promotion.id()), "Khuyến mại đã được xóa.");
    }

    private void runMutation(UiTaskRunner.CheckedRunnable operation, String successMessage) {
        if (operationInProgress || disposed) return;
        operationInProgress = true;
        setControlsBusy(true);
        UiTaskRunner.run(operation, () -> {
            if (disposed) return;
            operationInProgress = false;
            setControlsBusy(false);
            showNotice(successMessage);
            refresh();
        }, failure -> {
            if (disposed) return;
            operationInProgress = false;
            setControlsBusy(false);
            if (!redirectIfSessionEnded(failure)) showError(failure);
            if (!disposed) refresh();
        });
    }

    private void setControlsBusy(boolean busy) {
        addButton.setDisable(busy);
        refreshButton.setDisable(busy);
        retryButton.setDisable(busy);
        statusFilter.setDisable(busy);
        promotionTable.setDisable(busy || !hasLoadedData);
    }

    private void showLoading() {
        showOnly(loadingStateBox);
    }

    private void showOnly(VBox state) {
        for (VBox candidate : List.of(loadingStateBox, emptyStateBox, errorStateBox)) {
            boolean visible = candidate == state;
            candidate.setVisible(visible);
            candidate.setManaged(visible);
        }
        promotionTable.setVisible(state == null);
    }

    private boolean isCurrent(long request) {
        return !disposed && requestSequence.get() == request;
    }

    private void onSceneChanged(Scene oldScene, Scene newScene) {
        if (oldScene != null && newScene == null && wasAttached) {
            dispose();
            return;
        }
        if (newScene != null) wasAttached = true;
    }

    private void dispose() {
        disposed = true;
        requestSequence.incrementAndGet();
    }

    private boolean redirectIfSessionEnded(Throwable failure) {
        if (hasSecurityFailure(failure) && !sessions.isAuthenticated() && navigator != null) {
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

    private static String effectLabel(Promotion promotion, LocalDateTime now) {
        if (promotion.isUsableAt(now)) return "Đang hiệu lực";
        if (!promotion.active()) return "Đang tắt";
        if (now.isBefore(promotion.startsAt())) return "Chưa bắt đầu";
        return "Đã hết hạn";
    }

    private LocalDateTime currentPromotionTime() {
        return promotionReferenceTime == null ? LocalDateTime.now() : promotionReferenceTime;
    }

    private static String effectStyle(String effect) {
        return switch (effect) {
            case "Đang hiệu lực" -> "promotion-effect-live";
            case "Chưa bắt đầu" -> "promotion-effect-pending";
            case "Đã hết hạn" -> "promotion-effect-ended";
            default -> "promotion-effect-off";
        };
    }

    private static String formatDiscount(BigDecimal percent) {
        return percent.stripTrailingZeros().toPlainString().replace('.', ',') + "%";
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

    private void showNotice(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message);
        alert.setTitle("Đã cập nhật");
        alert.setHeaderText(null);
        UiDialogs.style(alert, promotionTable);
        alert.showAndWait();
    }

    private void showError(Throwable failure) {
        Alert alert = new Alert(Alert.AlertType.ERROR, UiErrors.message(failure));
        alert.setTitle("Không thể hoàn tất thao tác");
        alert.setHeaderText(null);
        UiDialogs.style(alert, promotionTable);
        alert.showAndWait();
    }
}
