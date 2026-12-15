package com.foodmanagement.ui.controller;

import com.foodmanagement.model.*;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import com.foodmanagement.service.DashboardService;
import com.foodmanagement.service.StatisticsService;
import com.foodmanagement.ui.IconFactory;
import com.foodmanagement.ui.InvoiceHistoryPresentation;
import com.foodmanagement.ui.UiErrors;
import com.foodmanagement.ui.UiTaskRunner;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.Consumer;

/** Role-specific presentation of a freshly authorized dashboard snapshot. */
public final class DashboardController {
    public enum Destination { SALES, TABLES, HISTORY, STATISTICS }
    private static final Locale VI = Locale.forLanguageTag("vi-VN");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEEE, dd/MM/uuuu", VI);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM", VI);
    private final DashboardService dashboard;
    private final SessionManager sessions;
    private UserSession session;
    private Consumer<Destination> navigation = destination -> { };
    private boolean attached = true, loading, wide;
    private long generation;

    @FXML private VBox viewRoot, stateBox, dashboardContent, chartSection, operationsSection, topSection;
    @FXML private ScrollPane dashboardScroll;
    @FXML private Label titleLabel, welcomeLabel, dateLabel, stateLabel, inconsistencyLabel;
    @FXML private ProgressIndicator loadingIndicator;
    @FXML private Button refreshButton, allHistoryButton;
    @FXML private GridPane kpiGrid;
    @FXML private FlowPane quickActions, operationsValues;
    @FXML private TableView<InvoiceHistoryEntry> recentTable;

    public DashboardController(DashboardService dashboard, SessionManager sessions) {
        this.dashboard = dashboard;
        this.sessions = sessions;
    }

    public void setNavigation(Consumer<Destination> navigation) { this.navigation = navigation; }

    @FXML private void initialize() {
        session = sessions.requireSession();
        titleLabel.setText(isAdmin() ? "Tổng quan kinh doanh" : "Tổng quan phục vụ");
        welcomeLabel.setText("Xin chào, " + session.fullName());
        dateLabel.setText(DATE.format(LocalDate.now(StatisticsService.BUSINESS_ZONE)));
        refreshButton.setGraphic(IconFactory.create(IconFactory.Name.REFRESH));
        addAction("Bán hàng", IconFactory.Name.SALES, Destination.SALES, true);
        if (isAdmin()) addAction("Quản lý bàn", IconFactory.Name.TABLES, Destination.TABLES, false);
        addAction("Lịch sử hóa đơn", IconFactory.Name.RECEIPT, Destination.HISTORY, false);
        if (isAdmin()) addAction("Thống kê", IconFactory.Name.STATISTICS, Destination.STATISTICS, false);
        allHistoryButton.setGraphic(IconFactory.create(IconFactory.Name.RECEIPT));
        configureRecentTable();
        kpiGrid.widthProperty().addListener((o, a, b) ->
                Platform.runLater(() -> arrangeKpis(kpiGrid.getWidth() >= 700)));
        viewRoot.sceneProperty().addListener((o, old, scene) -> {
            if (old != null && scene == null) {
                attached = false;
                generation++;
            }
        });
        refresh();
    }

    private boolean isAdmin() { return session.role() == RoleCode.ADMIN; }

    private void addAction(String label, IconFactory.Name icon, Destination destination, boolean primary) {
        Button button = new Button(label, IconFactory.create(icon));
        button.setId("dashboard" + destination.name() + "Action");
        button.getStyleClass().add(primary ? "primary-button" : "secondary-button");
        button.setOnAction(event -> navigate(destination));
        quickActions.getChildren().add(button);
    }

    private void navigate(Destination destination) {
        if (sessions.current().orElse(null) != session) return;
        if ((destination == Destination.TABLES || destination == Destination.STATISTICS) && !isAdmin()) return;
        navigation.accept(destination);
    }

    @FXML private void openHistory() { navigate(Destination.HISTORY); }

    @FXML private void refresh() {
        if (loading || !attached) return;
        clearData();
        if (sessions.current().orElse(null) != session) {
            showState("Phiên đăng nhập đã thay đổi. Vui lòng đăng nhập lại.", false);
            refreshButton.setDisable(true);
            return;
        }
        if (dashboard == null) {
            showState("Không thể tải tổng quan. Vui lòng thử lại.", false);
            return;
        }
        long ticket = ++generation;
        loading = true;
        refreshButton.setDisable(true);
        showState("Đang tải tổng quan…", true);
        UiTaskRunner.supply(() -> dashboard.load(session), data -> {
            if (!accept(ticket)) return;
            loading = false;
            refreshButton.setDisable(false);
            if (sessions.current().orElse(null) != session) {
                showState("Phiên đăng nhập đã thay đổi. Vui lòng đăng nhập lại.", false);
                refreshButton.setDisable(true);
                return;
            }
            render(data);
        }, failure -> {
            if (!accept(ticket)) return;
            loading = false;
            refreshButton.setDisable(false);
            showState(UiErrors.message(failure), false);
            if (sessions.current().orElse(null) != session) refreshButton.setDisable(true);
        });
    }

    private boolean accept(long ticket) {
        return attached && ticket == generation && viewRoot.getScene() != null
                && viewRoot.getScene().getWindow() != null;
    }

    private void clearData() {
        show(dashboardScroll, false);
        kpiGrid.getChildren().clear();
        kpiGrid.getColumnConstraints().clear();
        chartSection.getChildren().clear();
        topSection.getChildren().clear();
        operationsValues.getChildren().clear();
        recentTable.getItems().clear();
        show(chartSection, false);
        show(topSection, false);
    }

    private void showState(String text, boolean busy) {
        stateLabel.setText(text);
        show(loadingIndicator, busy);
        show(stateBox, true);
    }

    private void render(DashboardData data) {
        dateLabel.setText(DATE.format(data.date()));
        DashboardOperations ops = data.operations();
        if (data instanceof DashboardData.Admin admin && isAdmin()) {
            addKpi("Doanh thu hôm nay", money(admin.today().revenue()));
            addKpi("Doanh thu tháng này", money(admin.month().revenue()));
            addKpi("Hóa đơn hôm nay", Long.toString(admin.today().invoiceCount()));
            addKpi("Đơn đang mở", Long.toString(ops.openOrders()));
            renderChart(admin);
            renderTop(admin);
        } else if (data instanceof DashboardData.Staff && !isAdmin()) {
            addKpi("Bàn trống", Long.toString(ops.availableTables()));
            addKpi("Bàn đang phục vụ", Long.toString(ops.occupiedTables()));
            addKpi("Bàn ngừng hoạt động", Long.toString(ops.inactiveTables()));
            addKpi("Đơn đang mở", Long.toString(ops.openOrders()));
        } else {
            showState("Không có quyền xem tổng quan này.", false);
            return;
        }
        kpiGrid.getColumnConstraints().clear();
        arrangeKpis(kpiGrid.getWidth() >= 700);
        operationsValues.getChildren().addAll(
                operation("Bàn trống", ops.availableTables(), "dashboard-available"),
                operation("Đang phục vụ", ops.occupiedTables(), "dashboard-occupied"),
                operation("Ngừng hoạt động", ops.inactiveTables(), "dashboard-inactive"),
                operation("Đơn OPEN", ops.openOrders(), null));
        boolean inconsistent = ops.inactiveTablesWithOpenOrders() > 0;
        inconsistencyLabel.setText(inconsistent ? ops.inactiveTablesWithOpenOrders()
                + " bàn ngừng hoạt động vẫn có đơn OPEN. Vui lòng kiểm tra." : "");
        show(inconsistencyLabel, inconsistent);
        recentTable.getItems().setAll(data.recentInvoices());
        show(stateBox, false);
        show(dashboardScroll, true);
    }

    private void addKpi(String title, String value) {
        VBox tile = new VBox(4, new Label(title), new Label(value));
        tile.getStyleClass().add("dashboard-kpi");
        tile.getChildren().getFirst().getStyleClass().add("dashboard-caption");
        tile.getChildren().getLast().getStyleClass().add("dashboard-value");
        int index = kpiGrid.getChildren().size();
        kpiGrid.add(tile, index, 0);
    }

    private void arrangeKpis(boolean useFour) {
        if (wide == useFour && !kpiGrid.getColumnConstraints().isEmpty()) return;
        wide = useFour;
        var tiles = java.util.List.copyOf(kpiGrid.getChildren());
        kpiGrid.getChildren().clear();
        kpiGrid.getColumnConstraints().clear();
        int count = useFour ? 4 : 2;
        for (int i = 0; i < count; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(100.0 / count);
            kpiGrid.getColumnConstraints().add(column);
        }
        for (int i = 0; i < tiles.size(); i++) kpiGrid.add(tiles.get(i), i % count, i / count);
        kpiGrid.requestLayout();
        dashboardContent.requestLayout();
    }

    private HBox operation(String title, long count, String color) {
        HBox row = new HBox(6);
        row.setAlignment(Pos.CENTER_LEFT);
        if (color != null) {
            Region mark = new Region();
            mark.getStyleClass().addAll("dashboard-mark", color);
            row.getChildren().add(mark);
        }
        Label value = new Label(Long.toString(count));
        value.getStyleClass().add("field-label");
        row.getChildren().addAll(new Label(title), value);
        return row;
    }

    private void renderChart(DashboardData.Admin admin) {
        NumberAxis amount = new NumberAxis();
        amount.setLabel("VNĐ");
        amount.setForceZeroInRange(true);
        amount.setTickLabelFormatter(new javafx.util.StringConverter<>() {
            @Override public String toString(Number n) {
                return java.text.NumberFormat.getIntegerInstance(VI).format(n.longValue());
            }
            @Override public Number fromString(String s) { throw new UnsupportedOperationException(); }
        });
        BarChart<String, Number> chart = new BarChart<>(new CategoryAxis(), amount);
        chart.getStyleClass().add("dashboard-revenue-chart");
        chart.setAnimated(false);
        chart.setLegendVisible(false);
        chart.setBarGap(4);
        chart.setCategoryGap(12);
        chart.setPrefHeight(260);
        chart.setMinHeight(220);
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        for (RevenuePoint point : admin.week()) {
            var bar = new XYChart.Data<String, Number>(DAY.format(point.date()), point.revenue().doubleValue());
            String tip = point.date().format(DateTimeFormatter.ofPattern("dd/MM/uuuu", VI))
                    + "\n" + money(point.revenue());
            bar.nodeProperty().addListener((o, old, node) -> { if (node != null) Tooltip.install(node, new Tooltip(tip)); });
            series.getData().add(bar);
        }
        chart.getData().add(series);
        Label heading = new Label("Doanh thu 7 ngày gần nhất");
        heading.getStyleClass().add("section-heading");
        chartSection.getChildren().setAll(heading, chart);
        show(chartSection, true);
    }

    private void renderTop(DashboardData.Admin admin) {
        Label heading = new Label("Top 5 món tháng này");
        heading.getStyleClass().add("section-heading");
        topSection.getChildren().add(heading);
        if (admin.bestSellers().isEmpty()) {
            topSection.getChildren().add(new Label("Chưa có món bán trong tháng"));
        } else {
            int rank = 0;
            for (BestSellingFood food : admin.bestSellers()) {
                Label index = new Label(Integer.toString(++rank));
                index.getStyleClass().add("dashboard-rank");
                Label name = new Label(food.snapshotName());
                name.setTooltip(new Tooltip(food.snapshotName()));
                HBox.setHgrow(name, Priority.ALWAYS);
                name.setMaxWidth(Double.MAX_VALUE);
                Label quantity = new Label(food.quantity() + " món");
                quantity.getStyleClass().add("dashboard-caption");
                HBox row = new HBox(8, index, name, quantity);
                row.setAlignment(Pos.CENTER_LEFT);
                row.getStyleClass().add("dashboard-list-row");
                topSection.getChildren().add(row);
            }
        }
        show(topSection, true);
    }

    private void configureRecentTable() {
        recentTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        recentTable.getColumns().add(InvoiceHistoryPresentation.column("Mã hóa đơn", 85, 130,
                row -> row.invoice().invoiceNumber(), false));
        recentTable.getColumns().add(InvoiceHistoryPresentation.column("Thanh toán lúc", 115, 160,
                row -> InvoiceHistoryPresentation.date(row.invoice().paidAt()), false));
        recentTable.getColumns().add(InvoiceHistoryPresentation.column("Bàn", 65, 100,
                InvoiceHistoryEntry::tableName, false));
        recentTable.getColumns().add(InvoiceHistoryPresentation.column("Tổng tiền", 85, 125,
                row -> money(row.invoice().totalAmount()), true));
        recentTable.getColumns().add(InvoiceHistoryPresentation.column("Phương thức", 95, 120,
                row -> InvoiceHistoryPresentation.method(row.invoice().paymentMethod()), false));
        recentTable.setPlaceholder(new Label("Chưa có hóa đơn đã thanh toán"));
    }

    private static String money(java.math.BigDecimal amount) { return InvoiceHistoryPresentation.money(amount); }
    private static void show(javafx.scene.Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }
}
