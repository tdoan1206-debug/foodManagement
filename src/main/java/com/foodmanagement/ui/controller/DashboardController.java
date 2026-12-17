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
    private GridPane overviewRow, detailRow;
    private boolean widePanels;

    @FXML private VBox viewRoot, stateBox, dashboardContent, chartSection, operationsSection, topSection, recentSection;
    @FXML private ScrollPane dashboardScroll;
    @FXML private Label titleLabel, welcomeLabel, dateLabel, stateLabel, inconsistencyLabel;
    @FXML private ProgressIndicator loadingIndicator;
    @FXML private Button refreshButton, allHistoryButton;
    @FXML private GridPane kpiGrid;
    @FXML private FlowPane quickActions;
    @FXML private VBox operationsValues;
    @FXML private TableView<InvoiceHistoryEntry> recentTable;

    public DashboardController(DashboardService dashboard, SessionManager sessions) {
        this.dashboard = dashboard;
        this.sessions = sessions;
    }

    public void setNavigation(Consumer<Destination> navigation) { this.navigation = navigation; }

    @FXML private void initialize() {
        session = sessions.requireSession();
        if (isAdmin()) configureAdminLayout();
        else configureStaffLayout();
        titleLabel.setText(isAdmin() ? "Tổng quan kinh doanh" : "Tổng quan phục vụ");
        welcomeLabel.setText("Xin chào, " + session.fullName());
        dateLabel.setText(DATE.format(LocalDate.now(StatisticsService.BUSINESS_ZONE)));
        refreshButton.setGraphic(IconFactory.create(IconFactory.Name.REFRESH));
        addAction("Bán hàng", IconFactory.Name.SALES, Destination.SALES, true);
        addAction("Bàn phục vụ", IconFactory.Name.TABLES, Destination.TABLES, false);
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

    private void configureAdminLayout() {
        overviewRow = new GridPane();
        detailRow = new GridPane();
        overviewRow.setHgap(12); overviewRow.setVgap(12);
        detailRow.setHgap(12); detailRow.setVgap(12);
        dashboardContent.getChildren().removeAll(chartSection, operationsSection, topSection, recentSection);
        dashboardContent.getChildren().addAll(overviewRow, detailRow);
        dashboardContent.widthProperty().addListener((o, old, width) ->
                Platform.runLater(() -> arrangePanels(dashboardContent.getWidth() >= 920)));
        arrangePanels(false);
    }

    private void configureStaffLayout() {
        overviewRow = new GridPane();
        overviewRow.setHgap(12);
        overviewRow.setVgap(12);
        dashboardContent.getChildren().removeAll(operationsSection, recentSection);
        dashboardContent.getChildren().add(overviewRow);
        dashboardContent.widthProperty().addListener((o, old, width) ->
                Platform.runLater(() -> arrangeStaffPanels(dashboardContent.getWidth() >= 860)));
        arrangeStaffPanels(false);
    }

    private void arrangeStaffPanels(boolean useColumns) {
        if (widePanels == useColumns && !overviewRow.getChildren().isEmpty()) return;
        widePanels = useColumns;
        overviewRow.getChildren().clear();
        overviewRow.getColumnConstraints().clear();
        ColumnConstraints first = new ColumnConstraints();
        first.setPercentWidth(useColumns ? 33 : 100);
        overviewRow.getColumnConstraints().add(first);
        if (useColumns) {
            ColumnConstraints second = new ColumnConstraints();
            second.setPercentWidth(67);
            overviewRow.getColumnConstraints().add(second);
        }
        operationsSection.setMinWidth(0);
        recentSection.setMinWidth(0);
        overviewRow.add(operationsSection, 0, 0);
        overviewRow.add(recentSection, useColumns ? 1 : 0, useColumns ? 0 : 1);
    }

    private void arrangePanels(boolean useColumns) {
        if (widePanels == useColumns && !overviewRow.getChildren().isEmpty()) return;
        widePanels = useColumns;
        arrangePair(overviewRow, chartSection, operationsSection, useColumns, 67);
        arrangePair(detailRow, topSection, recentSection, useColumns, 38);
    }

    private void arrangePair(GridPane grid, Region first, Region second, boolean columns, double firstPercent) {
        grid.getChildren().clear();
        grid.getColumnConstraints().clear();
        ColumnConstraints firstColumn = new ColumnConstraints();
        firstColumn.setPercentWidth(columns ? firstPercent : 100);
        grid.getColumnConstraints().add(firstColumn);
        if (columns) {
            ColumnConstraints secondColumn = new ColumnConstraints();
            secondColumn.setPercentWidth(100 - firstPercent);
            grid.getColumnConstraints().add(secondColumn);
        }
        first.setMinWidth(0); second.setMinWidth(0);
        grid.add(first, 0, 0);
        grid.add(second, columns ? 1 : 0, columns ? 0 : 1);
    }

    private void addAction(String label, IconFactory.Name icon, Destination destination, boolean primary) {
        Button button = new Button(label, IconFactory.create(icon));
        button.setId("dashboard" + destination.name() + "Action");
        button.getStyleClass().add(primary ? "primary-button" : "secondary-button");
        if (!isAdmin()) {
            button.getStyleClass().add("dashboard-action-tile");
            button.setTooltip(new Tooltip(actionDescription(destination)));
            button.setContentDisplay(ContentDisplay.TOP);
            button.setGraphicTextGap(6);
            button.setAccessibleHelp(actionDescription(destination));
        }
        button.setOnAction(event -> navigate(destination));
        quickActions.getChildren().add(button);
    }

    private String actionDescription(Destination destination) {
        return switch (destination) {
            case SALES -> "Mở đơn và thanh toán";
            case TABLES -> "Xem tình trạng bàn";
            case HISTORY -> "Tra cứu hóa đơn đã thanh toán";
            case STATISTICS -> "";
        };
    }

    private void navigate(Destination destination) {
        if (sessions.current().orElse(null) != session) return;
        if (destination == Destination.STATISTICS && !isAdmin()) return;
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
            kpiGrid.getChildren().getLast().getStyleClass().add("dashboard-kpi-featured");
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
        if (isAdmin()) {
            long total = ops.availableTables() + ops.occupiedTables() + ops.inactiveTables();
            operationsValues.getChildren().add(statusRow("Tổng số bàn", total, null));
            HBox strip = new HBox();
            strip.setId("dashboardTableDistribution");
            strip.getStyleClass().add("dashboard-distribution");
            long[] counts = {ops.availableTables(), ops.occupiedTables(), ops.inactiveTables()};
            String[] colors = {"dashboard-available", "dashboard-occupied", "dashboard-inactive"};
            if (total == 0) {
                Region empty = new Region();
                empty.getStyleClass().add("dashboard-distribution-empty");
                HBox.setHgrow(empty, Priority.ALWAYS);
                strip.getChildren().add(empty);
            } else {
                for (int i = 0; i < counts.length; i++) {
                    if (counts[i] == 0) continue;
                    Region segment = new Region();
                    segment.getStyleClass().add(colors[i]);
                    segment.setMinWidth(0);
                    segment.prefWidthProperty().bind(strip.widthProperty().multiply((double) counts[i] / total));
                    strip.getChildren().add(segment);
                }
            }
            operationsValues.getChildren().add(strip);
            operationsValues.getChildren().addAll(
                    statusRow("Bàn trống", ops.availableTables(), "dashboard-available"),
                    statusRow("Đang phục vụ", ops.occupiedTables(), "dashboard-occupied"),
                    statusRow("Ngừng hoạt động", ops.inactiveTables(), "dashboard-inactive"),
                    new Separator(), statusRow("Đơn hàng đang mở", ops.openOrders(), null));
        } else {
            long total = ops.availableTables() + ops.occupiedTables() + ops.inactiveTables();
            HBox strip = distributionStrip(total, ops);
            operationsValues.getChildren().add(strip);
            operationsValues.getChildren().addAll(
                    statusRow("Bàn trống", ops.availableTables(), "dashboard-available"),
                    statusRow("Đang phục vụ", ops.occupiedTables(), "dashboard-occupied"),
                    statusRow("Ngừng hoạt động", ops.inactiveTables(), "dashboard-inactive"),
                    new Separator(), statusRow("Đơn đang mở", ops.openOrders(), null));
        }
        boolean inconsistent = ops.inactiveTablesWithOpenOrders() > 0;
        inconsistencyLabel.setText(inconsistent ? ops.inactiveTablesWithOpenOrders()
                + " bàn ngừng hoạt động vẫn có đơn OPEN. Vui lòng kiểm tra." : "");
        show(inconsistencyLabel, inconsistent);
        recentTable.getItems().setAll(data.recentInvoices());
        show(stateBox, false);
        show(dashboardScroll, true);
    }

    private HBox distributionStrip(long total, DashboardOperations ops) {
        HBox strip = new HBox();
        strip.setId("dashboardTableDistribution");
        strip.getStyleClass().add("dashboard-distribution");
        long[] counts = {ops.availableTables(), ops.occupiedTables(), ops.inactiveTables()};
        String[] colors = {"dashboard-available", "dashboard-occupied", "dashboard-inactive"};
        if (total == 0) {
            Region empty = new Region();
            empty.getStyleClass().add("dashboard-distribution-empty");
            HBox.setHgrow(empty, Priority.ALWAYS);
            strip.getChildren().add(empty);
        } else for (int i = 0; i < counts.length; i++) {
            if (counts[i] == 0) continue;
            Region segment = new Region();
            segment.getStyleClass().add(colors[i]);
            segment.setMinWidth(0);
            segment.prefWidthProperty().bind(strip.widthProperty().multiply((double) counts[i] / total));
            strip.getChildren().add(segment);
        }
        return strip;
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

    private HBox statusRow(String title, long count, String color) {
        HBox row = operation(title, count, color);
        row.getStyleClass().add("dashboard-status-row");
        row.setMaxWidth(Double.MAX_VALUE);
        Label value = (Label) row.getChildren().getLast();
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        row.getChildren().add(row.getChildren().size() - 1, spacer);
        value.setMinWidth(Region.USE_PREF_SIZE);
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
        chart.setCategoryGap(28);
        chart.setPrefHeight(220);
        chart.setMinHeight(200);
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
            long maxQuantity = admin.bestSellers().stream().mapToLong(BestSellingFood::quantity).max().orElse(0);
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
                ProgressBar bar = new ProgressBar(maxQuantity > 0 ? Math.max(0, (double) food.quantity() / maxQuantity) : 0);
                bar.getStyleClass().add("dashboard-rank-bar");
                bar.setMinWidth(48); bar.setPrefWidth(64); bar.setMaxWidth(64);
                row.getChildren().add(bar);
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
