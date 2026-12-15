package com.foodmanagement.ui.controller;

import com.foodmanagement.model.*;
import com.foodmanagement.service.StatisticsService;
import com.foodmanagement.ui.IconFactory;
import com.foodmanagement.ui.InvoiceHistoryPresentation;
import com.foodmanagement.ui.UiErrors;
import com.foodmanagement.ui.UiTaskRunner;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/** Displays a single authorized statistics report at a time. */
public final class StatisticsController {
    private static final Locale VI = Locale.forLanguageTag("vi-VN");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM", VI);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MM/uuuu", VI);
    private final StatisticsService statistics;
    private boolean syncing;
    private boolean attached = true;
    private boolean inFlight;
    private long generation;
    private long activeGeneration;
    private Query active;
    private Query pending;
    private StatisticsReport displayed;
    private boolean wideKpis, wideLower;

    private record Query(StatisticsPeriod period, StatisticsGranularity granularity) { }

    @FXML private VBox viewRoot, reportContent, stateBox, paymentChartBox;
    @FXML private ScrollPane reportScroll;
    @FXML private ProgressIndicator loadingIndicator;
    @FXML private Label stateLabel, periodLabel, emptyLabel;
    @FXML private ToggleButton todayButton, monthButton, customButton;
    @FXML private DatePicker startDate, endDate;
    @FXML private ComboBox<StatisticsGranularity> grouping;
    @FXML private Button applyButton, refreshButton;
    @FXML private GridPane kpiGrid, lowerGrid;
    @FXML private VBox revenueKpi, countKpi, discountKpi, averageKpi, paymentPane, topPane;
    @FXML private Label revenueValue, countValue, discountValue, averageValue, subtotalValue, quantityValue;
    @FXML private LineChart<Number, Number> revenueChart;
    @FXML private NumberAxis timeAxis, revenueAxis;
    @FXML private PieChart paymentChart;
    @FXML private Label cashRevenue, cashCount, cashShare, transferRevenue, transferCount, transferShare, paymentEmpty;
    @FXML private TableView<BestSellingFood> topTable;

    public StatisticsController(StatisticsService statistics) {
        this.statistics = statistics;
    }

    @FXML private void initialize() {
        startDate.setEditable(false);
        endDate.setEditable(false);
        StringConverter<LocalDate> dates = new StringConverter<>() {
            private final DateTimeFormatter format = DateTimeFormatter.ofPattern("dd/MM/uuuu", VI);
            @Override public String toString(LocalDate value) { return value == null ? "" : format.format(value); }
            @Override public LocalDate fromString(String value) {
                return value == null || value.isBlank() ? null : LocalDate.parse(value, format);
            }
        };
        startDate.setConverter(dates);
        endDate.setConverter(dates);
        grouping.setItems(FXCollections.observableArrayList(StatisticsGranularity.values()));
        grouping.setConverter(new StringConverter<>() {
            @Override public String toString(StatisticsGranularity value) {
                return value == StatisticsGranularity.MONTH ? "Theo tháng" : "Theo ngày";
            }
            @Override public StatisticsGranularity fromString(String value) { throw new UnsupportedOperationException(); }
        });
        grouping.setValue(StatisticsGranularity.DAY);
        refreshButton.setGraphic(IconFactory.create(IconFactory.Name.REFRESH));
        revenueChart.setAnimated(false);
        revenueChart.setCreateSymbols(true);
        revenueChart.setLegendVisible(false);
        revenueAxis.setForceZeroInRange(true);
        revenueAxis.setTickLabelFormatter(new StringConverter<>() {
            @Override public String toString(Number value) {
                return NumberFormat.getNumberInstance(VI).format(value.longValue());
            }
            @Override public Number fromString(String value) { throw new UnsupportedOperationException(); }
        });
        paymentChart.setAnimated(false);
        paymentChart.setLegendVisible(false);
        paymentChart.setLabelsVisible(false);
        configureTopTable();
        kpiGrid.widthProperty().addListener((o, a, width) ->
                Platform.runLater(() -> arrangeKpis(kpiGrid.getWidth() >= 700)));
        lowerGrid.widthProperty().addListener((o, a, width) ->
                Platform.runLater(() -> arrangeLower(lowerGrid.getWidth() >= 780)));
        arrangeKpis(false);
        arrangeLower(false);
        revenueChart.widthProperty().addListener((o, a, width) -> updateTicks());
        startDate.valueProperty().addListener((o, a, b) -> datesChanged());
        endDate.valueProperty().addListener((o, a, b) -> datesChanged());
        grouping.valueProperty().addListener((o, a, b) -> { if (!syncing && b != null) requestReport(); });
        viewRoot.sceneProperty().addListener((o, old, scene) -> {
            if (old != null && scene == null) {
                attached = false;
                generation++;
                pending = null;
            }
        });
        selectMonth();
    }

    private void configureTopTable() {
        topTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        var rank = new TableColumn<BestSellingFood, String>("Hạng");
        rank.setMinWidth(48);
        rank.setPrefWidth(52);
        rank.setSortable(false);
        rank.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : Integer.toString(getIndex() + 1));
            }
        });
        topTable.getColumns().add(rank);
        topTable.getColumns().add(InvoiceHistoryPresentation.column("Món", 100, 160, BestSellingFood::snapshotName, false));
        topTable.getColumns().add(InvoiceHistoryPresentation.column("SL", 45, 52,
                food -> Long.toString(food.quantity()), true));
        topTable.getColumns().add(InvoiceHistoryPresentation.column("Giá trị bán", 90, 115,
                food -> InvoiceHistoryPresentation.money(food.grossSales()), true));
        topTable.setPlaceholder(new Label("Chưa có món bán trong kỳ"));
    }

    private void arrangeKpis(boolean wide) {
        if (wideKpis == wide && !kpiGrid.getColumnConstraints().isEmpty()) return;
        wideKpis = wide;
        kpiGrid.getChildren().clear();
        kpiGrid.getColumnConstraints().clear();
        int columns = wide ? 4 : 2;
        for (int i = 0; i < columns; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(100.0 / columns);
            column.setFillWidth(true);
            kpiGrid.getColumnConstraints().add(column);
        }
        VBox[] cards = {revenueKpi, countKpi, discountKpi, averageKpi};
        for (int i = 0; i < cards.length; i++) kpiGrid.add(cards[i], i % columns, i / columns);
        kpiGrid.requestLayout();
        reportContent.requestLayout();
    }

    private void arrangeLower(boolean wide) {
        if (wideLower == wide && !lowerGrid.getColumnConstraints().isEmpty()) return;
        wideLower = wide;
        lowerGrid.getChildren().clear();
        lowerGrid.getColumnConstraints().clear();
        ColumnConstraints first = new ColumnConstraints();
        first.setPercentWidth(wide ? 38 : 100);
        lowerGrid.getColumnConstraints().add(first);
        if (wide) {
            ColumnConstraints second = new ColumnConstraints();
            second.setPercentWidth(62);
            lowerGrid.getColumnConstraints().add(second);
        }
        lowerGrid.add(paymentPane, 0, 0);
        lowerGrid.add(topPane, wide ? 1 : 0, wide ? 0 : 1);
        lowerGrid.requestLayout();
        reportContent.requestLayout();
    }

    @FXML private void selectToday() {
        LocalDate today = LocalDate.now(StatisticsService.BUSINESS_ZONE);
        selectPeriod(todayButton, today, today);
    }

    @FXML private void selectMonth() {
        LocalDate today = LocalDate.now(StatisticsService.BUSINESS_ZONE);
        selectPeriod(monthButton, today.withDayOfMonth(1), today.withDayOfMonth(today.lengthOfMonth()));
    }

    @FXML private void selectCustom() {
        customButton.setSelected(true);
        invalidateDisplay("Chọn khoảng ngày rồi nhấn Áp dụng");
    }

    private void selectPeriod(ToggleButton button, LocalDate start, LocalDate end) {
        syncing = true;
        try {
            button.setSelected(true);
            startDate.setValue(start);
            endDate.setValue(end);
        } finally { syncing = false; }
        requestReport();
    }

    private void datesChanged() {
        if (syncing) return;
        customButton.setSelected(true);
        invalidateDisplay("Nhấn Áp dụng để xem khoảng ngày đã chọn");
    }

    @FXML private void apply() {
        requestReport();
    }

    @FXML private void refresh() {
        if (todayButton.isSelected()) selectToday();
        else if (monthButton.isSelected()) selectMonth();
        else requestReport();
    }

    private void requestReport() {
        LocalDate start = startDate.getValue(), end = endDate.getValue();
        if (start == null || end == null || start.isAfter(end) || start.isBefore(LocalDate.of(1000, 1, 1))
                || end.isAfter(LocalDate.of(9999, 12, 30))
                || ChronoUnit.DAYS.between(start, end) >= StatisticsService.MAX_DAYS) {
            invalidateDisplay("Khoảng ngày phải hợp lệ và tối đa 366 ngày");
            return;
        }
        Query query = new Query(new StatisticsPeriod(start, end), grouping.getValue());
        if (inFlight && query.equals(active) && pending == null && generation == activeGeneration) return;
        generation++;
        pending = query;
        clearReport();
        showState("Đang tải báo cáo…", true, start, end);
        if (!inFlight) launch();
    }

    private void invalidateDisplay(String message) {
        generation++;
        pending = null;
        clearReport();
        showState(message, false, null, null);
    }

    private void launch() {
        if (!attached || pending == null) return;
        active = pending;
        pending = null;
        Query query = active;
        long ticket = generation;
        activeGeneration = ticket;
        inFlight = true;
        UiTaskRunner.supply(() -> statistics.report(query.period(), query.granularity()), report -> {
            inFlight = false;
            if (!attached) return;
            if (ticket == generation) render(report);
            if (pending != null) launch();
        }, failure -> {
            inFlight = false;
            if (!attached) return;
            if (ticket == generation) {
                clearReport();
                showState(UiErrors.message(failure), false, query.period().start(), query.period().end());
            }
            if (pending != null) launch();
        });
    }

    private void clearReport() {
        displayed = null;
        show(reportScroll, false);
        revenueChart.getData().clear();
        paymentChart.getData().clear();
        topTable.getItems().clear();
    }

    private void showState(String message, boolean loading, LocalDate start, LocalDate end) {
        stateLabel.setText(message);
        show(loadingIndicator, loading);
        show(stateBox, true);
        periodLabel.setText(start == null ? "Chưa áp dụng khoảng ngày"
                : "Khoảng thống kê  " + date(start) + " – " + date(end));
    }

    private void render(StatisticsReport report) {
        displayed = report;
        var overview = report.overview();
        revenueValue.setText(money(overview.revenue()));
        countValue.setText(Long.toString(overview.invoiceCount()));
        discountValue.setText(money(overview.discount()));
        averageValue.setText(money(overview.averageInvoice()));
        subtotalValue.setText(money(overview.subtotal()));
        quantityValue.setText(Long.toString(overview.quantitySold()));
        periodLabel.setText("Khoảng thống kê  " + date(report.period().start()) + " – " + date(report.period().end()));
        show(emptyLabel, overview.invoiceCount() == 0);
        renderRevenue(report);
        renderPayments(report);
        topTable.setItems(FXCollections.observableArrayList(report.bestSellers()));
        show(stateBox, false);
        show(reportScroll, true);
    }

    private void renderRevenue(StatisticsReport report) {
        var series = new XYChart.Series<Number, Number>();
        for (int i = 0; i < report.revenueSeries().size(); i++) {
            RevenuePoint point = report.revenueSeries().get(i);
            var data = new XYChart.Data<Number, Number>(i, point.revenue().doubleValue());
            String label = report.granularity() == StatisticsGranularity.DAY ? date(point.date()) : MONTH.format(point.date());
            String tooltip = label + "\n" + money(point.revenue()) + "\n" + point.invoiceCount() + " hóa đơn";
            data.nodeProperty().addListener((o, old, node) -> {
                if (node != null) Tooltip.install(node, new Tooltip(tooltip));
            });
            series.getData().add(data);
        }
        revenueChart.getData().setAll(series);
        updateTicks();
    }

    private void updateTicks() {
        if (displayed == null) return;
        var points = displayed.revenueSeries();
        int count = points.size();
        int labels = Math.max(2, (int) (Math.max(200, revenueChart.getWidth() - 100) / 78));
        timeAxis.setAutoRanging(false);
        timeAxis.setLowerBound(count <= 1 ? -0.5 : 0);
        timeAxis.setUpperBound(count <= 1 ? 0.5 : count - 1);
        timeAxis.setTickUnit(count <= 1 ? 0.5 : Math.max(1, (int) Math.ceil((count - 1.0) / (labels - 1))));
        var formatter = displayed.granularity() == StatisticsGranularity.DAY
                ? (displayed.period().start().getYear() == displayed.period().end().getYear() ? DAY
                : DateTimeFormatter.ofPattern("dd/MM/uu", VI)) : MONTH;
        timeAxis.setTickLabelFormatter(new StringConverter<>() {
            @Override public String toString(Number value) {
                double n = value.doubleValue();
                int index = (int) Math.round(n);
                return Math.abs(n - index) < 0.001 && index >= 0 && index < points.size()
                        ? formatter.format(points.get(index).date()) : "";
            }
            @Override public Number fromString(String value) { throw new UnsupportedOperationException(); }
        });
    }

    private void renderPayments(StatisticsReport report) {
        BigDecimal total = report.overview().revenue();
        for (PaymentStatistics payment : report.payments()) {
            boolean cash = payment.method() == PaymentMethod.CASH;
            (cash ? cashRevenue : transferRevenue).setText(money(payment.revenue()));
            (cash ? cashCount : transferCount).setText(payment.invoiceCount() + " hóa đơn");
            BigDecimal share = total.signum() == 0 ? BigDecimal.ZERO
                    : payment.revenue().multiply(BigDecimal.valueOf(100)).divide(total, 1, RoundingMode.HALF_UP);
            (cash ? cashShare : transferShare).setText(NumberFormat.getNumberInstance(VI).format(share) + "%");
            if (total.signum() > 0 && payment.revenue().signum() > 0) {
                var slice = new PieChart.Data(cash ? "Tiền mặt" : "Chuyển khoản", payment.revenue().doubleValue());
                slice.nodeProperty().addListener((o, old, node) -> {
                    if (node != null) Platform.runLater(() ->
                            node.getStyleClass().add(cash ? "payment-cash" : "payment-transfer"));
                });
                paymentChart.getData().add(slice);
            }
        }
        show(paymentChart, total.signum() > 0);
        show(paymentEmpty, total.signum() == 0);
    }

    private static String money(BigDecimal value) { return InvoiceHistoryPresentation.money(value); }
    private static String date(LocalDate value) { return value.format(DateTimeFormatter.ofPattern("dd/MM/uuuu", VI)); }
    private static void show(javafx.scene.Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }
}
