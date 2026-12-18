package com.foodmanagement.ui.controller;

import com.foodmanagement.model.Category;
import com.foodmanagement.model.Food;
import com.foodmanagement.model.FoodOrder;
import com.foodmanagement.model.InvoiceDetails;
import com.foodmanagement.model.OrderDetail;
import com.foodmanagement.model.OrderLinePricing;
import com.foodmanagement.model.OrderStatus;
import com.foodmanagement.model.OrderSummary;
import com.foodmanagement.model.Promotion;
import com.foodmanagement.model.RestaurantTable;
import com.foodmanagement.model.RestaurantTableStatus;
import com.foodmanagement.model.SalesMenuItem;
import com.foodmanagement.service.BusinessException;
import com.foodmanagement.service.CategoryService;
import com.foodmanagement.service.FoodService;
import com.foodmanagement.service.ImageLoader;
import com.foodmanagement.service.ImageStorageService;
import com.foodmanagement.service.OrderService;
import com.foodmanagement.service.PaymentService;
import com.foodmanagement.service.RestaurantTableService;
import com.foodmanagement.ui.IconFactory;
import com.foodmanagement.ui.UiDialogs;
import com.foodmanagement.ui.UiErrors;
import com.foodmanagement.ui.UiTaskRunner;
import com.foodmanagement.ui.AppNavigator;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Alert;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.event.ActionEvent;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.io.IOException;
import java.util.function.Consumer;

/** Table selection, menu browsing, and persisted order entry for ADMIN and STAFF. */
public final class SalesController {
    private final OrderService orders;
    private final FoodService foods;
    private final CategoryService categories;
    private final RestaurantTableService tables;
    private final PaymentService payments;
    private final SessionManager sessions;
    private final AppNavigator navigator;
    private final ImageLoader imageLoader = new ImageLoader(new ImageStorageService());
    private final AtomicLong requestSequence = new AtomicLong();
    private final ObservableList<SalesMenuItem> visibleFoods = FXCollections.observableArrayList();
    private final ObservableList<OrderDetail> orderDetails = FXCollections.observableArrayList();
    private java.util.Map<Long, OrderLinePricing> linePricingByDetailId = java.util.Map.of();

    private List<RestaurantTable> allTables = List.of();
    private List<SalesMenuItem> allAvailableFoods = List.of();
    private List<Category> activeCategories = List.of();
    private FoodOrder currentOrder;
    private RestaurantTable currentTable;
    private boolean disposed;
    private boolean tableOperationInProgress;
    private boolean addingFood;
    private boolean updatingDetails;
    private boolean menuLoaded;
    private boolean paymentFlowOpen;
    private BigDecimal orderSubtotal = BigDecimal.ZERO.setScale(2);
    private BigDecimal orderDiscount = BigDecimal.ZERO.setScale(2);
    private BigDecimal orderTotal = BigDecimal.ZERO.setScale(2);
    private Long recommendationTableId;
    private Long recommendationOrderId;

    @FXML private StackPane viewRoot;
    @FXML private VBox tableSelectionView;
    @FXML private TextField tableSearchField;
    @FXML private StackPane tableSearchIcon;
    @FXML private Button refreshTablesButton;
    @FXML private javafx.scene.control.ScrollPane tableScrollPane;
    @FXML private TilePane tableTiles;
    @FXML private Label availableTablesLabel, occupiedTablesLabel, inactiveTablesLabel;
    @FXML private VBox tableLoadingBox;
    @FXML private VBox tableEmptyBox;
    @FXML private Label tableEmptyTitle;
    @FXML private VBox tableErrorBox;
    @FXML private Label tableErrorLabel;
    @FXML private Label tableResultLabel;

    @FXML private BorderPane orderView;
    @FXML private HBox salesWorkspace;
    @FXML private VBox salesMenuPane, salesOrderPane;
    @FXML private Button backToTablesButton;
    @FXML private Button refreshOrderButton;
    @FXML private Label orderTableLabel;
    @FXML private Label orderCodeLabel;
    @FXML private Label orderStatusLabel;
    @FXML private StackPane menuSearchIcon;
    @FXML private TextField menuSearchField;
    @FXML private ComboBox<CategoryFilter> categoryFilter;
    @FXML private ListView<SalesMenuItem> menuList;
    @FXML private VBox menuLoadingBox;
    @FXML private VBox menuEmptyBox;
    @FXML private Label menuEmptyTitle;
    @FXML private VBox menuErrorBox;
    @FXML private Label menuErrorLabel;
    @FXML private Label menuResultLabel;
    @FXML private ListView<OrderDetail> detailsList;
    @FXML private VBox detailsEmptyBox;
    @FXML private VBox detailsLoadingBox;
    @FXML private Label itemCountLabel;
    @FXML private Label orderMessageLabel;
    @FXML private Label subtotalLabel;
    @FXML private Label discountLabel;
    @FXML private Label totalLabel;
    @FXML private Button paymentButton;

    public SalesController(OrderService orders, FoodService foods, CategoryService categories,
                           RestaurantTableService tables) {
        this(orders, foods, categories, tables, null, null, null);
    }

    public SalesController(OrderService orders, FoodService foods, CategoryService categories,
                           RestaurantTableService tables, PaymentService payments,
                           SessionManager sessions, AppNavigator navigator) {
        this.orders = orders;
        this.foods = foods;
        this.categories = categories;
        this.tables = tables;
        this.payments = payments;
        this.sessions = sessions;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        tableSearchIcon.getChildren().setAll(IconFactory.create(IconFactory.Name.SEARCH));
        menuSearchIcon.getChildren().setAll(IconFactory.create(IconFactory.Name.SEARCH));
        backToTablesButton.setGraphic(IconFactory.create(IconFactory.Name.BACK));
        refreshOrderButton.setGraphic(IconFactory.create(IconFactory.Name.REFRESH));
        refreshTablesButton.setGraphic(IconFactory.create(IconFactory.Name.REFRESH));
        salesWorkspace.widthProperty().addListener((observable, oldWidth, width) -> resizeWorkspace(width.doubleValue()));
        resizeWorkspace(salesWorkspace.getWidth());
        menuList.setItems(visibleFoods);
        menuList.setCellFactory(list -> new FoodCell());
        menuList.setFixedCellSize(96);
        detailsList.setItems(orderDetails);
        detailsList.setCellFactory(list -> new OrderDetailCell());
        categoryFilter.setItems(FXCollections.observableArrayList(CategoryFilter.all()));
        categoryFilter.getSelectionModel().selectFirst();
        tableSearchField.textProperty().addListener((observable, oldValue, newValue) -> renderTables());
        menuSearchField.textProperty().addListener((observable, oldValue, newValue) -> renderMenu());
        categoryFilter.valueProperty().addListener((observable, oldValue, newValue) -> renderMenu());
        viewRoot.sceneProperty().addListener((observable, oldScene, newScene) -> {
            if (oldScene != null && newScene == null) dispose();
        });
        showTableSelection();
        refreshTables();
    }

    private void resizeWorkspace(double width) {
        if (salesOrderPane == null || width <= 0) return;
        double orderWidth = width >= 860 ? Math.max(320, width * 0.40) : Math.min(360, Math.max(300, width - 16));
        salesOrderPane.setPrefWidth(orderWidth);
        salesOrderPane.setMaxWidth(width >= 860 ? 560 : Double.MAX_VALUE);
        salesMenuPane.setMinWidth(width >= 860 ? 0 : 280);
    }

    @FXML
    private void refreshTables() {
        refreshTables(null);
    }

    private void refreshTables(Consumer<Boolean> onFinished) {
        if (disposed || tableOperationInProgress) {
            if (onFinished != null) onFinished.accept(false);
            return;
        }
        long request = requestSequence.incrementAndGet();
        tableResultLabel.setText("Đang tải bàn");
        showTableState(tableLoadingBox);
        refreshTablesButton.setDisable(true);
        AtomicReference<List<RestaurantTable>> loaded = new AtomicReference<>();
        UiTaskRunner.run(() -> loaded.set(List.copyOf(tables.findAll())), () -> {
            if (!isCurrent(request)) return;
            allTables = loaded.get();
            refreshTablesButton.setDisable(false);
            renderTables();
            if (recommendationTableId != null) {
                RestaurantTable requested = allTables.stream().filter(row -> row.id() == recommendationTableId)
                        .findFirst().orElse(null);
                if (requested == null || !requested.active() || requested.hasInactiveOpenOrder()) {
                    tableResultLabel.setText("Đơn đã được cập nhật nhưng bàn đã thay đổi. Hãy mở bàn thủ công.");
                    tableErrorLabel.setText("Combo đã được thêm thành công. Hãy chọn lại bàn để tiếp tục.");
                    showTableState(tableErrorBox);
                    recommendationTableId = null; recommendationOrderId = null;
                } else openRecommendationOrder(requested, recommendationOrderId);
            }
            if (onFinished != null) onFinished.accept(true);
        }, failure -> {
            if (!isCurrent(request)) return;
            allTables = List.of();
            refreshTablesButton.setDisable(false);
            tableResultLabel.setText("Không tải được trạng thái bàn");
            tableErrorLabel.setText(UiErrors.message(failure));
            showTableState(tableErrorBox);
            if (onFinished != null) onFinished.accept(false);
        });
    }

    @FXML
    private void backToTables() {
        requestSequence.incrementAndGet();
        tableOperationInProgress = false;
        addingFood = false;
        updatingDetails = false;
        paymentFlowOpen = false;
        currentOrder = null;
        currentTable = null;
        menuLoaded = false;
        orderDetails.clear();
        visibleFoods.clear();
        clearOrderMessage();
        showTableSelection();
        refreshTables();
    }

    @FXML
    private void refreshOrderData() {
        if (currentOrder == null || addingFood || updatingDetails) return;
        loadOrderData(requestSequence.incrementAndGet());
    }

    private void openTable(RestaurantTable table) {
        if (disposed || tableOperationInProgress || !table.active()
                || table.hasInactiveOpenOrder()) return;
        tableOperationInProgress = true;
        long request = requestSequence.incrementAndGet();
        refreshTablesButton.setDisable(true);
        tableResultLabel.setText(table.serviceStatus() == RestaurantTableStatus.OCCUPIED
                ? "Đang mở đơn hiện có" : "Đang tạo đơn cho " + table.name());
        tableTiles.setDisable(true);
        AtomicReference<FoodOrder> opened = new AtomicReference<>();
        UiTaskRunner.run(() -> opened.set(orders.openOrCreateForTable(table.id())), () -> {
            if (!isCurrent(request)) return;
            tableOperationInProgress = false;
            refreshTablesButton.setDisable(false);
            tableTiles.setDisable(false);
            currentOrder = opened.get();
            currentTable = table;
            orderTableLabel.setText(table.name());
            orderCodeLabel.setText("Đơn #" + currentOrder.id());
            orderStatusLabel.setText("Đang phục vụ");
            showOrderView();
            loadOrderData(requestSequence.incrementAndGet());
        }, failure -> {
            if (!isCurrent(request)) return;
            tableOperationInProgress = false;
            refreshTablesButton.setDisable(false);
            tableTiles.setDisable(false);
            showOpenTableError(failure);
            refreshTables();
        });
    }

    public void openOrderFromRecommendation(long tableId, long orderId) {
        if (tableId <= 0 || orderId <= 0) return;
        recommendationTableId = tableId;
        recommendationOrderId = orderId;
        if (!allTables.isEmpty()) {
            allTables.stream().filter(table -> table.id() == tableId).findFirst().ifPresentOrElse(
                    table -> openRecommendationOrder(table, orderId),
                    this::refreshTables);
        }
    }

    private void openRecommendationOrder(RestaurantTable table, long expectedOrderId) {
        if (disposed || tableOperationInProgress) return;
        if (!table.active() || table.hasInactiveOpenOrder()) {
            recommendationTableId = null; recommendationOrderId = null;
            tableErrorLabel.setText("Combo đã được thêm thành công nhưng bàn hiện không thể mở. Hãy tải lại danh sách.");
            showTableState(tableErrorBox);
            return;
        }
        tableOperationInProgress = true;
        long request = requestSequence.incrementAndGet();
        AtomicReference<FoodOrder> opened = new AtomicReference<>();
        UiTaskRunner.run(() -> {
            RestaurantTable latest = tables.findById(table.id()).orElse(null);
            if (latest == null || !latest.active() || latest.hasInactiveOpenOrder())
                throw new BusinessException("Đơn đã được thêm nhưng bàn hiện không thể mở tự động.");
            if (tables.findStatusInconsistencies().stream().anyMatch(row -> row.id() == table.id()))
                throw new BusinessException("Đơn đã được thêm nhưng dữ liệu bàn không nhất quán.");
            FoodOrder current = orders.findOpenByTableId(table.id()).orElse(null);
            if (current == null || current.id() != expectedOrderId)
                throw new BusinessException("Đơn đã thay đổi. Tải lại danh sách bàn để cập nhật trạng thái.");
            opened.set(current);
        }, () -> {
            if (!isCurrent(request)) return;
            tableOperationInProgress = false;
            currentOrder = opened.get(); currentTable = table;
            recommendationTableId = null; recommendationOrderId = null;
            orderTableLabel.setText(table.name()); orderCodeLabel.setText("Đơn #" + currentOrder.id());
            orderStatusLabel.setText("Đang phục vụ");
            showOrderView(); loadOrderData(requestSequence.incrementAndGet());
        }, failure -> {
            if (!isCurrent(request)) return;
            tableOperationInProgress = false;
            recommendationTableId = null; recommendationOrderId = null;
            showOpenTableError(failure); refreshTables();
        });
    }

    private void loadOrderData(long request) {
        menuLoaded = false;
        showMenuState(menuLoadingBox);
        detailsLoadingBox.setVisible(true);
        detailsLoadingBox.setManaged(true);
        refreshOrderButton.setDisable(true);
        AtomicReference<OrderScreenData> loaded = new AtomicReference<>();
        UiTaskRunner.run(() -> {
            long orderId = currentOrder.id();
            long tableId = currentTable.id();
            OrderSummary summary = orders.findSummaryByOrderId(orderId);
            FoodOrder order = summary.order();
            if (order.status() != OrderStatus.OPEN || order.tableId() != tableId) {
                throw new BusinessException("Đơn hàng không còn mở cho bàn hiện tại. Vui lòng tải lại trạng thái bàn.");
            }
            List<Category> active = List.copyOf(categories.findActiveForSales());
            List<SalesMenuItem> available = List.copyOf(foods.findAvailableForSales());
            loaded.set(new OrderScreenData(summary, active, available));
        }, () -> {
            if (!isCurrent(request)) return;
            OrderScreenData data = loaded.get();
            currentOrder = data.summary().order();
            activeCategories = data.categories();
            allAvailableFoods = data.foods();
            applySummary(data.summary());
            configureCategoryFilter();
            menuLoaded = true;
            refreshOrderButton.setDisable(false);
            detailsLoadingBox.setVisible(false);
            detailsLoadingBox.setManaged(false);
            renderDetails();
            renderMenu();
            clearOrderMessage();
        }, failure -> {
            if (!isCurrent(request)) return;
            refreshOrderButton.setDisable(false);
            detailsLoadingBox.setVisible(false);
            detailsLoadingBox.setManaged(false);
            renderDetails();
            menuErrorLabel.setText(UiErrors.message(failure));
            showMenuState(menuErrorBox);
            orderMessageLabel.setText(UiErrors.message(failure));
            orderMessageLabel.getStyleClass().setAll("sales-order-message", "status-error");
        });
    }

    private void configureCategoryFilter() {
        List<CategoryFilter> filters = new ArrayList<>();
        filters.add(CategoryFilter.all());
        activeCategories.stream().map(CategoryFilter::from).forEach(filters::add);
        categoryFilter.setItems(FXCollections.observableArrayList(filters));
        categoryFilter.getSelectionModel().selectFirst();
    }

    private void renderTables() {
        if (disposed) return;
        String query = fold(tableSearchField.getText());
        List<RestaurantTable> visible = allTables.stream()
                .filter(table -> query.isEmpty() || fold(table.name()).contains(query))
                .toList();
        updateTableOverview();
        tableTiles.getChildren().setAll(visible.stream().map(this::createTableCard).toList());
        tableResultLabel.setText("Hiển thị " + visible.size() + " trên " + allTables.size() + " bàn");
        if (allTables.isEmpty()) {
            tableEmptyTitle.setText("Chưa có bàn");
            showTableState(tableEmptyBox);
        } else if (visible.isEmpty()) {
            tableEmptyTitle.setText("Không tìm thấy bàn phù hợp");
            showTableState(tableEmptyBox);
        } else {
            showTableState(tableScrollPane);
        }
    }

    private void updateTableOverview() {
        availableTablesLabel.setText(Long.toString(allTables.stream()
                .filter(table -> table.serviceStatus() == RestaurantTableStatus.AVAILABLE).count()));
        occupiedTablesLabel.setText(Long.toString(allTables.stream()
                .filter(table -> table.serviceStatus() == RestaurantTableStatus.OCCUPIED).count()));
        inactiveTablesLabel.setText(Long.toString(allTables.stream()
                .filter(table -> table.serviceStatus() == RestaurantTableStatus.INACTIVE).count()));
    }

    private VBox createTableCard(RestaurantTable table) {
        VBox card = new VBox(9);
        card.setId("salesTableCard-" + table.id());
        card.getStyleClass().add("sales-table-card");
        if (table.serviceStatus() == RestaurantTableStatus.OCCUPIED) card.getStyleClass().add("table-card-occupied");
        if (table.serviceStatus() == RestaurantTableStatus.INACTIVE) card.getStyleClass().add("table-card-inactive");
        card.setAccessibleText(table.name() + ", " + statusText(table));

        Label name = new Label(table.name());
        name.setGraphic(IconFactory.create(IconFactory.Name.TABLES));
        name.setGraphicTextGap(8);
        name.getStyleClass().add("sales-table-name");
        name.setWrapText(true);
        HBox status = new HBox(7);
        status.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        Circle dot = new Circle(4);
        dot.getStyleClass().add("sales-status-dot");
        dot.getStyleClass().add(switch (table.serviceStatus()) {
            case AVAILABLE -> "sales-status-dot-available";
            case OCCUPIED -> "sales-status-dot-occupied";
            case INACTIVE -> "sales-status-dot-inactive";
        });
        Label statusLabel = new Label(statusText(table));
        statusLabel.getStyleClass().addAll("sales-table-status", switch (table.serviceStatus()) {
            case AVAILABLE -> "sales-table-status-available";
            case OCCUPIED -> "sales-table-status-occupied";
            case INACTIVE -> "sales-table-status-inactive";
        });
        status.getChildren().addAll(dot, statusLabel);
        Label meta = new Label(table.capacity() + " chỗ ngồi");
        meta.getStyleClass().add("sales-table-meta");
        Button openButton = new Button(table.serviceStatus() == RestaurantTableStatus.OCCUPIED
                ? "Mở đơn" : "Bắt đầu phục vụ");
        openButton.setId("openSalesTable-" + table.id());
        openButton.getStyleClass().addAll("secondary-button", "sales-table-open");
        openButton.setMaxWidth(Double.MAX_VALUE);
        openButton.setAccessibleText((table.serviceStatus() == RestaurantTableStatus.OCCUPIED
                ? "Mở đơn đang phục vụ tại " : "Tạo đơn mới tại ") + table.name());
        openButton.setDisable(!table.active() || table.hasInactiveOpenOrder() || tableOperationInProgress);
        openButton.setOnAction(event -> openTable(table));
        card.getChildren().addAll(name, status, meta, openButton);
        return card;
    }

    private void renderMenu() {
        if (disposed || !menuLoaded) return;
        String query = fold(menuSearchField.getText());
        CategoryFilter selected = categoryFilter.getValue();
        Long selectedCategoryId = selected == null ? null : selected.id();
        List<SalesMenuItem> filtered = allAvailableFoods.stream()
                .filter(item -> selectedCategoryId == null || item.food().categoryId() == selectedCategoryId)
                .filter(item -> query.isEmpty() || fold(item.food().name()).contains(query)
                        || fold(item.food().description()).contains(query))
                .toList();
        visibleFoods.setAll(filtered);
        menuResultLabel.setText("Hiển thị " + filtered.size() + " trên " + allAvailableFoods.size() + " món");
        if (allAvailableFoods.isEmpty()) {
            menuEmptyTitle.setText("Chưa có món đang kinh doanh");
            showMenuState(menuEmptyBox);
        } else if (filtered.isEmpty()) {
            menuEmptyTitle.setText("Không tìm thấy món phù hợp");
            showMenuState(menuEmptyBox);
        } else {
            showMenuState(menuList);
        }
        updateAddControls();
    }

    private void renderDetails() {
        List<OrderDetail> sorted = orderDetails.stream()
                .sorted(Comparator.comparingLong(OrderDetail::id)).toList();
        orderDetails.setAll(sorted);
        long quantity = orderDetails.stream().mapToLong(OrderDetail::quantity).sum();
        itemCountLabel.setText(quantity + " món");
        subtotalLabel.setText(formatVnd(orderSubtotal));
        discountLabel.setText(orderDiscount.signum() == 0 ? formatVnd(orderDiscount)
                : "−" + formatVnd(orderDiscount));
        totalLabel.setText(formatVnd(orderTotal));
        boolean empty = orderDetails.isEmpty();
        detailsList.setVisible(!empty);
        detailsList.setManaged(!empty);
        detailsEmptyBox.setVisible(empty);
        detailsEmptyBox.setManaged(empty);
        updatePaymentButton();
    }

    private void addFood(Food food) {
        if (addingFood || updatingDetails || currentOrder == null || !menuLoaded) return;
        addingFood = true;
        long request = requestSequence.incrementAndGet();
        long orderId = currentOrder.id();
        refreshOrderButton.setDisable(true);
        orderMessageLabel.setText("Đang lưu " + food.name());
        orderMessageLabel.getStyleClass().setAll("sales-order-message");
        updateAddControls();
        AtomicReference<OrderDetail> saved = new AtomicReference<>();
        AtomicReference<OrderSummary> refreshed = new AtomicReference<>();
        UiTaskRunner.run(() -> {
            saved.set(orders.addFoodToOpenOrder(orderId, food.id(), 1));
            refreshed.set(orders.findSummaryByOrderId(orderId));
        }, () -> {
            if (!isCurrent(request)) return;
            addingFood = false;
            refreshOrderButton.setDisable(false);
            OrderDetail savedDetail = saved.get();
            applySummary(refreshed.get());
            orderMessageLabel.setText("Đã lưu " + savedDetail.foodNameSnapshot());
            orderMessageLabel.getStyleClass().setAll("sales-order-message", "status-success");
            updateAddControls();
        }, failure -> {
            if (!isCurrent(request)) return;
            addingFood = false;
            refreshOrderButton.setDisable(false);
            orderMessageLabel.setText(UiErrors.message(failure));
            orderMessageLabel.getStyleClass().setAll("sales-order-message", "status-error");
            AtomicReference<OrderSummary> latest = new AtomicReference<>();
            UiTaskRunner.run(() -> latest.set(orders.findSummaryByOrderId(orderId)), () -> {
                if (!isCurrent(request) || currentOrder == null || currentOrder.id() != orderId) return;
                if (latest.get() != null) applySummary(latest.get());
                updateAddControls();
            }, ignored -> updateAddControls());
        });
    }

    private void updateAddControls() {
        if (menuList == null) return;
        boolean locked = paymentFlowOpen;
        menuList.setDisable(addingFood || updatingDetails || !menuLoaded || locked);
        detailsList.setDisable(updatingDetails || locked);
        backToTablesButton.setDisable(updatingDetails || locked);
        refreshOrderButton.setDisable(addingFood || updatingDetails || locked);
        updatePaymentButton();
    }

    @FXML
    private void openPayment() {
        if (!canOpenPayment()) return;
        paymentFlowOpen = true;
        updateAddControls();
        long orderId = currentOrder.id();
        String tableName = currentTable.name();
        try {
            navigator.openModal("/fxml/payment.fxml", "Thanh toán", 560,
                    PaymentDialogController.class, dialog -> dialog.configure(orderId, tableName,
                            () -> {
                                paymentFlowOpen = false;
                                updateAddControls();
                            }, invoice -> paymentCompleted(invoice, dialog::ownerRefreshCompleted),
                            this::orderUnavailable));
        } catch (IOException | RuntimeException failure) {
            paymentFlowOpen = false;
            orderMessageLabel.setText(UiErrors.message(failure));
            orderMessageLabel.getStyleClass().setAll("sales-order-message", "status-error");
            updateAddControls();
        }
    }

    private boolean canOpenPayment() {
        if (disposed || paymentFlowOpen || addingFood || updatingDetails || !menuLoaded
                || currentOrder == null || currentTable == null || orderDetails.isEmpty()
                || payments == null || navigator == null || sessions == null
                || currentOrder.status() != OrderStatus.OPEN) return false;
        return sessions.current().map(session -> session.role() == RoleCode.ADMIN
                || session.role() == RoleCode.STAFF).orElse(false);
    }

    private void updatePaymentButton() {
        if (paymentButton == null) return;
        boolean available = canOpenPayment();
        paymentButton.setDisable(!available);
        if (available) {
            paymentButton.setTooltip(new Tooltip("Mở báo giá và chọn phương thức thanh toán"));
        } else if (payments == null) {
            paymentButton.setTooltip(new Tooltip("Thanh toán hiện chưa được cấu hình"));
        } else if (currentOrder == null || currentTable == null) {
            paymentButton.setTooltip(new Tooltip("Mở một bàn và thêm ít nhất một món trước khi thanh toán"));
        } else if (orderDetails.isEmpty()) {
            paymentButton.setTooltip(new Tooltip("Đơn hàng cần có ít nhất một món"));
        } else if (addingFood || updatingDetails || paymentFlowOpen) {
            paymentButton.setTooltip(new Tooltip("Đợi thao tác trên đơn hoàn tất"));
        } else if (sessions == null || sessions.current().isEmpty()) {
            paymentButton.setTooltip(new Tooltip("Vui lòng đăng nhập lại để thanh toán"));
        } else {
            paymentButton.setTooltip(new Tooltip("Chỉ thanh toán đơn đang mở"));
        }
    }

    private void paymentCompleted(InvoiceDetails invoice, Consumer<Boolean> onRefreshFinished) {
        if (currentOrder == null || invoice.invoice().orderId() != currentOrder.id()) return;
        clearCurrentOrder();
        showTableSelection();
        refreshTables(onRefreshFinished);
    }

    private void orderUnavailable() {
        clearCurrentOrder();
        showTableSelection();
        refreshTables();
    }

    private void clearCurrentOrder() {
        currentOrder = null;
        currentTable = null;
        menuLoaded = false;
        orderDetails.clear();
        linePricingByDetailId = java.util.Map.of();
        orderSubtotal = BigDecimal.ZERO.setScale(2);
        orderDiscount = BigDecimal.ZERO.setScale(2);
        orderTotal = BigDecimal.ZERO.setScale(2);
        clearOrderMessage();
        renderDetails();
        updateAddControls();
    }

    private void applySummary(OrderSummary summary) {
        currentOrder = summary.order();
        orderDetails.setAll(summary.details());
        linePricingByDetailId = summary.lines().stream().collect(java.util.stream.Collectors.toUnmodifiableMap(
                line -> line.detail().id(), line -> line));
        orderSubtotal = summary.subtotal();
        orderDiscount = summary.discountAmount();
        orderTotal = summary.totalAmount();
        renderDetails();
    }

    private void changeQuantity(OrderDetail detail, int delta) {
        if (currentOrder == null) return;
        String pending = delta > 0 ? "Đang tăng số lượng món" : "Đang giảm số lượng món";
        String success = delta > 0 ? "Đã tăng số lượng món." : "Đã giảm số lượng món.";
        runDetailMutation(detail.orderId(), pending, success,
                () -> orders.changeDetailQuantity(detail.orderId(), detail.id(), delta), null);
    }

    private void deleteDetail(OrderDetail detail) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Xóa “" + detail.foodNameSnapshot() + "” khỏi đơn hàng?", ButtonType.CANCEL, ButtonType.OK);
        confirm.getDialogPane().setId("deleteOrderDetailConfirm");
        confirm.setTitle("Xóa món khỏi đơn");
        confirm.setHeaderText(null);
        UiDialogs.style(confirm, viewRoot);
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
        runDetailMutation(detail.orderId(), "Đang xóa món khỏi đơn", "Đã xóa món khỏi đơn.",
                () -> orders.deleteDetail(detail.orderId(), detail.id()), null);
    }

    private void editNote(OrderDetail detail) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Ghi chú món");
        dialog.setHeaderText(detail.foodNameSnapshot());
        DialogPane pane = dialog.getDialogPane();
        ButtonType saveType = new ButtonType("Lưu", ButtonType.OK.getButtonData());
        pane.getButtonTypes().setAll(saveType, ButtonType.CANCEL);
        TextArea noteEditor = new TextArea(detail.note() == null ? "" : detail.note());
        noteEditor.setId("orderDetailNoteEditor");
        noteEditor.setPromptText("Ví dụ: ít cay, không hành...");
        noteEditor.setWrapText(true);
        noteEditor.setPrefRowCount(4);
        noteEditor.setMaxWidth(Double.MAX_VALUE);
        Label error = new Label();
        error.setId("orderDetailNoteError");
        error.setWrapText(true);
        error.getStyleClass().addAll("sales-order-message", "status-error");
        VBox content = new VBox(8, new Label("Ghi chú tối đa 255 ký tự"), noteEditor, error);
        content.setPrefWidth(360);
        pane.setContent(content);
        UiDialogs.style(dialog, viewRoot);
        Button save = (Button) pane.lookupButton(saveType);
        save.setId("saveOrderDetailNoteButton");
        save.addEventFilter(ActionEvent.ACTION, event -> {
            event.consume();
            error.setText("");
            runDetailMutation(detail.orderId(), "Đang lưu ghi chú", "Đã lưu ghi chú.",
                    () -> orders.updateDetailNote(detail.orderId(), detail.id(), noteEditor.getText()),
                    dialog::close, failure -> error.setText(UiErrors.message(failure)));
        });
        dialog.showAndWait();
    }

    private void runDetailMutation(long orderId, String pending, String success,
                                   UiTaskRunner.CheckedRunnable mutation, Runnable onSuccess) {
        runDetailMutation(orderId, pending, success, mutation, onSuccess, null);
    }

    private void runDetailMutation(long orderId, String pending, String success,
                                   UiTaskRunner.CheckedRunnable mutation, Runnable onSuccess,
                                   java.util.function.Consumer<Throwable> inlineFailure) {
        if (disposed || updatingDetails || currentOrder == null || currentOrder.id() != orderId) return;
        updatingDetails = true;
        long request = requestSequence.incrementAndGet();
        orderMessageLabel.setText(pending);
        orderMessageLabel.getStyleClass().setAll("sales-order-message");
        updateAddControls();
        AtomicReference<OrderSummary> persisted = new AtomicReference<>();
        AtomicReference<Throwable> mutationFailure = new AtomicReference<>();
        UiTaskRunner.run(() -> {
            try {
                mutation.run();
            } catch (Exception failure) {
                mutationFailure.set(failure);
            }
            try {
                persisted.set(orders.findSummaryByOrderId(orderId));
            } catch (Exception refreshFailure) {
                if (mutationFailure.get() != null) mutationFailure.get().addSuppressed(refreshFailure);
                else mutationFailure.set(refreshFailure);
            }
        }, () -> {
            if (!isCurrent(request) || currentOrder == null || currentOrder.id() != orderId) return;
            updatingDetails = false;
            updateAddControls();
            if (persisted.get() != null) applySummary(persisted.get());
            Throwable failure = mutationFailure.get();
            if (failure == null) {
                orderMessageLabel.setText(success);
                orderMessageLabel.getStyleClass().setAll("sales-order-message", "status-success");
                if (onSuccess != null) onSuccess.run();
            } else {
                orderMessageLabel.setText(UiErrors.message(failure));
                orderMessageLabel.getStyleClass().setAll("sales-order-message", "status-error");
                if (inlineFailure != null) inlineFailure.accept(failure);
            }
        }, failure -> {
            if (!isCurrent(request)) return;
            updatingDetails = false;
            updateAddControls();
            orderMessageLabel.setText(UiErrors.message(failure));
            orderMessageLabel.getStyleClass().setAll("sales-order-message", "status-error");
            if (inlineFailure != null) inlineFailure.accept(failure);
        });
    }

    private void showTableSelection() {
        tableSelectionView.setVisible(true);
        tableSelectionView.setManaged(true);
        orderView.setVisible(false);
        orderView.setManaged(false);
    }

    private void showOrderView() {
        tableSelectionView.setVisible(false);
        tableSelectionView.setManaged(false);
        orderView.setVisible(true);
        orderView.setManaged(true);
    }

    private void showTableState(Node visibleNode) {
        for (Node node : List.of(tableScrollPane, tableLoadingBox, tableEmptyBox, tableErrorBox)) {
            boolean visible = node == visibleNode;
            node.setVisible(visible);
            node.setManaged(visible);
        }
    }

    private void showMenuState(Node visibleNode) {
        for (Node node : List.of(menuList, menuLoadingBox, menuEmptyBox, menuErrorBox)) {
            boolean visible = node == visibleNode;
            node.setVisible(visible);
            node.setManaged(visible);
        }
    }

    private void clearOrderMessage() {
        orderMessageLabel.setText("");
        orderMessageLabel.getStyleClass().setAll("sales-order-message");
    }

    private void showOpenTableError(Throwable failure) {
        Alert alert = new Alert(Alert.AlertType.ERROR, UiErrors.message(failure), ButtonType.OK);
        alert.setTitle("Không thể mở bàn");
        alert.setHeaderText(null);
        UiDialogs.style(alert, viewRoot);
        alert.showAndWait();
    }

    private boolean isCurrent(long request) {
        return !disposed && requestSequence.get() == request;
    }

    private void dispose() {
        if (disposed) return;
        disposed = true;
        requestSequence.incrementAndGet();
        imageLoader.clear();
    }

    private static String statusText(RestaurantTable table) {
        if (table.hasInactiveOpenOrder()) return "Cần kiểm tra dữ liệu đơn";
        return switch (table.serviceStatus()) {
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

    private static String formatVnd(BigDecimal amount) {
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.forLanguageTag("vi-VN"));
        DecimalFormat format = new DecimalFormat("#,##0.##' ₫'", symbols);
        format.setRoundingMode(java.math.RoundingMode.UNNECESSARY);
        return format.format(amount);
    }

    private final class FoodCell extends ListCell<SalesMenuItem> {
        private final HBox row = new HBox(12);
        private final ImageView image = new ImageView();
        private final VBox text = new VBox(3);
        private final Label name = new Label();
        private final Label description = new Label();
        private final Label offer = new Label();
        private final VBox action = new VBox(6);
        private final Label price = new Label();
        private final Button addButton = new Button("Thêm");

        private FoodCell() {
            row.getStyleClass().add("sales-food-row");
            image.setFitWidth(68);
            image.setFitHeight(68);
            image.setPreserveRatio(true);
            image.setSmooth(true);
            image.getStyleClass().add("sales-food-image");
            text.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(text, javafx.scene.layout.Priority.ALWAYS);
            name.getStyleClass().add("sales-food-name");
            name.setWrapText(true);
            description.getStyleClass().add("sales-food-description");
            description.setWrapText(true);
            offer.getStyleClass().add("sales-food-offer");
            offer.setWrapText(true);
            price.getStyleClass().add("sales-food-price");
            addButton.getStyleClass().addAll("secondary-button", "sales-food-add");
            addButton.setGraphic(IconFactory.create(IconFactory.Name.ADD));
            addButton.setId("addFoodButton");
            addButton.setOnAction(event -> {
                SalesMenuItem item = getItem();
                if (item != null && item.food() != null) addFood(item.food());
            });
            action.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);
            action.getChildren().addAll(price, addButton);
            text.getChildren().addAll(name, description, offer);
            row.getChildren().addAll(image, text, action);
        }

        @Override
        protected void updateItem(SalesMenuItem item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null || item.food() == null) {
                setText(null);
                setGraphic(null);
                return;
            }
            Food food = item.food();
            image.setImage(imageLoader.loadFood(food.id(), food.imagePath(), 68, 68));
            name.setText(food.name());
            description.setText(food.description() == null || food.description().isBlank()
                    ? "" : food.description());
            price.setText(formatVnd(food.price()));
            Promotion promotion = item.promotion();
            offer.setText(promotion == null ? "" : "Ưu đãi " + formatPercent(promotion.discountPercent())
                    + " · " + promotion.name());
            offer.setVisible(promotion != null);
            offer.setManaged(promotion != null);
            addButton.setAccessibleText("Thêm " + food.name() + " vào đơn");
            addButton.setDisable(addingFood || !menuLoaded);
            setText(null);
            setGraphic(row);
        }
    }

    private final class OrderDetailCell extends ListCell<OrderDetail> {
        private final VBox row = new VBox(4);
        private final Label name = new Label();
        private final HBox totals = new HBox(8);
        private final Label price = new Label();
        private final Label offer = new Label();
        private final Label lineTotal = new Label();
        private final Label note = new Label();
        private final HBox actions = new HBox(5);
        private final Button decrease = new Button("−");
        private final Label quantity = new Label();
        private final Button increase = new Button("+");
        private final Button editNote = new Button();
        private final Button delete = new Button();

        private OrderDetailCell() {
            row.getStyleClass().add("sales-detail-row");
            name.getStyleClass().add("sales-detail-name");
            name.setWrapText(true);
            price.getStyleClass().add("sales-detail-meta");
            lineTotal.getStyleClass().add("sales-detail-total");
            HBox.setHgrow(price, javafx.scene.layout.Priority.ALWAYS);
            totals.getChildren().addAll(price, lineTotal);
            note.getStyleClass().add("sales-detail-note");
            offer.getStyleClass().add("sales-detail-offer");
            offer.setWrapText(true);
            note.setWrapText(true);
            decrease.getStyleClass().addAll("sales-quantity-button", "secondary-button");
            increase.getStyleClass().addAll("sales-quantity-button", "secondary-button");
            quantity.getStyleClass().add("sales-quantity-value");
            quantity.setMinWidth(24);
            quantity.setAlignment(javafx.geometry.Pos.CENTER);
            decrease.setTooltip(new Tooltip("Giảm số lượng"));
            increase.setTooltip(new Tooltip("Tăng số lượng"));
            editNote.setGraphic(IconFactory.create(IconFactory.Name.EDIT));
            editNote.setTooltip(new Tooltip("Sửa ghi chú"));
            editNote.getStyleClass().addAll("sales-detail-action", "secondary-button");
            delete.setGraphic(IconFactory.create(IconFactory.Name.DELETE));
            delete.setTooltip(new Tooltip("Xóa món khỏi đơn"));
            delete.getStyleClass().addAll("sales-detail-action", "secondary-button");
            actions.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
            HBox commandSpacer = new HBox();
            HBox.setHgrow(commandSpacer, javafx.scene.layout.Priority.ALWAYS);
            actions.getChildren().addAll(decrease, quantity, increase, commandSpacer, editNote, delete);
            decrease.setOnAction(event -> { OrderDetail current = getItem(); if (current != null) changeQuantity(current, -1); });
            increase.setOnAction(event -> { OrderDetail current = getItem(); if (current != null) changeQuantity(current, 1); });
            editNote.setOnAction(event -> { OrderDetail current = getItem(); if (current != null) editNote(current); });
            delete.setOnAction(event -> { OrderDetail current = getItem(); if (current != null) deleteDetail(current); });
            row.getChildren().addAll(name, offer, totals, actions, note);
        }

        @Override
        protected void updateItem(OrderDetail detail, boolean empty) {
            super.updateItem(detail, empty);
            if (empty || detail == null) {
                setText(null);
                setGraphic(null);
                return;
            }
            name.setText(detail.foodNameSnapshot());
            OrderLinePricing pricing = linePricingByDetailId.get(detail.id());
            BigDecimal gross = pricing == null ? detail.lineTotal() : pricing.grossAmount();
            BigDecimal discount = pricing == null ? BigDecimal.ZERO.setScale(2) : pricing.discountAmount();
            Promotion applied = pricing == null ? null : pricing.promotion();
            price.setText("Gốc " + formatVnd(gross));
            lineTotal.setText((applied == null ? "Tổng " : "Còn ")
                    + formatVnd(pricing == null ? gross : pricing.totalAmount()));
            offer.setText(applied == null ? "" : "Khuyến mại " + applied.name() + " · "
                    + formatPercent(applied.discountPercent()) + " · −" + formatVnd(discount));
            offer.setVisible(applied != null);
            offer.setManaged(applied != null);
            quantity.setText(Integer.toString(detail.quantity()));
            decrease.setId("decreaseOrderDetail-" + detail.id());
            increase.setId("increaseOrderDetail-" + detail.id());
            editNote.setId("editOrderDetailNote-" + detail.id());
            delete.setId("deleteOrderDetail-" + detail.id());
            decrease.setAccessibleText("Giảm số lượng " + detail.foodNameSnapshot());
            increase.setAccessibleText("Tăng số lượng " + detail.foodNameSnapshot());
            editNote.setAccessibleText("Sửa ghi chú " + detail.foodNameSnapshot());
            delete.setAccessibleText("Xóa " + detail.foodNameSnapshot() + " khỏi đơn");
            decrease.setDisable(updatingDetails || detail.quantity() <= 1);
            increase.setDisable(updatingDetails || detail.quantity() >= 1000);
            editNote.setDisable(updatingDetails);
            delete.setDisable(updatingDetails);
            boolean hasNote = detail.note() != null && !detail.note().isBlank();
            note.setText(hasNote ? detail.note() : "");
            note.setVisible(hasNote);
            note.setManaged(hasNote);
            setText(null);
            setGraphic(row);
        }
    }

    private record OrderScreenData(OrderSummary summary, List<Category> categories, List<SalesMenuItem> foods) { }

    private static String formatPercent(BigDecimal percent) {
        return percent.stripTrailingZeros().toPlainString() + "%";
    }

    private record CategoryFilter(Long id, String label) {
        static CategoryFilter all() { return new CategoryFilter(null, "Tất cả danh mục"); }
        static CategoryFilter from(Category category) { return new CategoryFilter(category.id(), category.name()); }
        @Override public String toString() { return label; }
    }
}
