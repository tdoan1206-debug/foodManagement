package com.foodmanagement.ui.controller;

import com.foodmanagement.model.InvoiceHistoryEntry;
import com.foodmanagement.model.InvoiceHistoryFilter;
import com.foodmanagement.model.PaymentMethod;
import com.foodmanagement.service.InvoiceHistoryService;
import com.foodmanagement.ui.AppNavigator;
import com.foodmanagement.ui.IconFactory;
import com.foodmanagement.ui.InvoiceHistoryPresentation;
import com.foodmanagement.ui.UiDialogs;
import com.foodmanagement.ui.UiErrors;
import com.foodmanagement.ui.UiTaskRunner;
import javafx.collections.FXCollections;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import javafx.util.StringConverter;

import static com.foodmanagement.ui.InvoiceHistoryPresentation.column;

public final class InvoiceHistoryController {
    private final InvoiceHistoryService history;
    private final AppNavigator navigator;
    private InvoiceHistoryFilter applied = InvoiceHistoryFilter.defaults();
    private long request;
    private boolean loading;
    private boolean dirty;

    @FXML private VBox viewRoot;
    @FXML private TextField invoiceSearch;
    @FXML private DatePicker startDate;
    @FXML private DatePicker endDate;
    @FXML private ComboBox<String> paymentFilter;
    @FXML private Button applyButton;
    @FXML private Button clearButton;
    @FXML private Button refreshButton;
    @FXML private Button previousButton;
    @FXML private Button nextButton;
    @FXML private Label countLabel;
    @FXML private Label pageLabel;
    @FXML private Label rangeLabel;
    @FXML private Label statusLabel;
    @FXML private ProgressIndicator loadingIndicator;
    @FXML private TableView<InvoiceHistoryEntry> invoiceTable;

    public InvoiceHistoryController(InvoiceHistoryService history, AppNavigator navigator) {
        this.history = history;
        this.navigator = navigator;
    }

    @FXML private void initialize() {
        paymentFilter.setItems(FXCollections.observableArrayList("Tất cả", "Tiền mặt", "Chuyển khoản"));
        paymentFilter.getSelectionModel().selectFirst();
        startDate.setEditable(false);
        endDate.setEditable(false);
        StringConverter<LocalDate> dateConverter = new StringConverter<>() {
            private final DateTimeFormatter format = DateTimeFormatter.ofPattern("dd/MM/uuuu");
            @Override public String toString(LocalDate date) { return date == null ? "" : format.format(date); }
            @Override public LocalDate fromString(String text) {
                return text == null || text.isBlank() ? null : LocalDate.parse(text, format);
            }
        };
        startDate.setConverter(dateConverter);
        endDate.setConverter(dateConverter);
        invoiceTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        invoiceTable.getColumns().addAll(
                column("Mã hóa đơn", 95, 125, e -> e.invoice().invoiceNumber(), false),
                column("Thanh toán lúc", 120, 145, e -> InvoiceHistoryPresentation.date(e.invoice().paidAt()), false),
                column("Bàn", 60, 85, InvoiceHistoryEntry::tableName, false),
                column("Nhân viên", 85, 135, InvoiceHistoryEntry::settledByName, false),
                column("Tổng tiền", 100, 120, e -> InvoiceHistoryPresentation.money(e.invoice().totalAmount()), true),
                column("Phương thức", 105, 125, e -> InvoiceHistoryPresentation.method(e.invoice().paymentMethod()), false));
        TableColumn<InvoiceHistoryEntry, InvoiceHistoryEntry> action = new TableColumn<>("Thao tác");
        action.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue()));
        action.setMinWidth(115);
        action.setPrefWidth(115);
        action.getStyleClass().add("history-action-column");
        action.setSortable(false);
        action.setCellFactory(ignored -> new TableCell<>() {
            private final Button button = new Button("Xem chi tiết");
            {
                button.getStyleClass().add("history-detail-button");
                button.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
                button.setOnAction(event -> {
                    InvoiceHistoryEntry entry = getTableRow().getItem();
                    if (entry != null && !loading) openDetail(entry.invoice().id());
                });
            }
            @Override protected void updateItem(InvoiceHistoryEntry item, boolean empty) {
                super.updateItem(item, empty);
                button.setId(empty || item == null ? null : "history-detail-" + item.invoice().id());
                setGraphic(empty ? null : button);
            }
        });
        invoiceTable.getColumns().add(action);
        invoiceTable.setPlaceholder(new Label("Chưa có hóa đơn."));
        refreshButton.setGraphic(IconFactory.create(IconFactory.Name.REFRESH));
        applyButton.setGraphic(IconFactory.create(IconFactory.Name.SEARCH));
        invoiceSearch.textProperty().addListener((o, old, value) -> changed());
        startDate.valueProperty().addListener((o, old, value) -> changed());
        endDate.valueProperty().addListener((o, old, value) -> changed());
        paymentFilter.valueProperty().addListener((o, old, value) -> changed());
        viewRoot.sceneProperty().addListener((o, old, scene) -> {
            if (old != null && scene == null) request++;
        });
        load(applied);
    }

    private void changed() {
        dirty = true;
        updateButtons();
    }

    @FXML private void applyFilters() {
        if (loading) return;
        LocalDate start = startDate.getValue();
        LocalDate end = endDate.getValue();
        if (start != null && end != null && start.isAfter(end)) {
            status("Ngày bắt đầu không được sau ngày kết thúc.", true);
            return;
        }
        String method = switch (paymentFilter.getValue()) {
            case "Tiền mặt" -> PaymentMethod.CASH.name();
            case "Chuyển khoản" -> PaymentMethod.TRANSFER_SIMULATED.name();
            default -> null;
        };
        dirty = false;
        applied = new InvoiceHistoryFilter(invoiceSearch.getText(), start, end, method, 0,
                InvoiceHistoryFilter.DEFAULT_PAGE_SIZE);
        load(applied);
    }

    @FXML private void clearFilters() {
        if (loading) return;
        invoiceSearch.clear();
        startDate.setValue(null);
        endDate.setValue(null);
        paymentFilter.getSelectionModel().selectFirst();
        dirty = false;
        applied = InvoiceHistoryFilter.defaults();
        load(applied);
    }

    @FXML private void refresh() {
        if (!loading) load(applied);
    }

    @FXML private void previousPage() {
        if (!loading && !dirty && applied.pageIndex() > 0) load(page(applied.pageIndex() - 1));
    }

    @FXML private void nextPage() {
        if (!loading && !dirty && !nextButton.isDisabled()) load(page(applied.pageIndex() + 1));
    }

    private InvoiceHistoryFilter page(int index) {
        return new InvoiceHistoryFilter(applied.invoiceNumber(), applied.startDate(), applied.endDate(),
                applied.paymentMethod(), index, applied.pageSize());
    }

    private void load(InvoiceHistoryFilter filter) {
        long current = ++request;
        loading = true;
        status("Đang tải danh sách hóa đơn…", false);
        updateButtons();
        UiTaskRunner.supply(() -> history.search(filter), result -> {
            if (current != request) return;
            int lastPage = result.totalCount() == 0 ? 0 : (int) ((result.totalCount() - 1) / filter.pageSize());
            if (filter.pageIndex() > lastPage) {
                load(new InvoiceHistoryFilter(filter.invoiceNumber(), filter.startDate(), filter.endDate(),
                        filter.paymentMethod(), lastPage, filter.pageSize()));
                return;
            }
            applied = filter;
            loading = false;
            invoiceTable.setItems(FXCollections.observableArrayList(result.entries()));
            long total = result.totalCount();
            countLabel.setText(total + " hóa đơn");
            pageLabel.setText(total == 0 ? "Trang 0 / 0" : "Trang " + (filter.pageIndex() + 1) + " / " + (lastPage + 1));
            long first = total == 0 ? 0 : (long) filter.pageIndex() * filter.pageSize() + 1;
            long last = total == 0 ? 0 : first + result.entries().size() - 1;
            rangeLabel.setText(first + "–" + last + " trên " + total);
            boolean filtered = filter.invoiceNumber() != null && !filter.invoiceNumber().isBlank()
                    || filter.startDate() != null || filter.endDate() != null || filter.paymentMethod() != null;
            invoiceTable.setPlaceholder(new Label(filtered ? "Không có hóa đơn phù hợp bộ lọc." : "Chưa có hóa đơn."));
            status("", false);
            previousButton.setDisable(filter.pageIndex() == 0);
            nextButton.setDisable(filter.pageIndex() >= lastPage);
            updateButtons();
        }, failure -> {
            if (current != request) return;
            loading = false;
            invoiceTable.getItems().clear();
            countLabel.setText("—");
            pageLabel.setText("—");
            rangeLabel.setText("—");
            previousButton.setDisable(true);
            nextButton.setDisable(true);
            status(UiErrors.message(failure), true);
            updateButtons();
        });
    }

    private void updateButtons() {
        if (applyButton == null) return;
        applyButton.setDisable(loading);
        clearButton.setDisable(loading);
        refreshButton.setDisable(loading);
        invoiceTable.setDisable(loading);
        loadingIndicator.setVisible(loading);
        loadingIndicator.setManaged(loading);
        if (loading || dirty) {
            previousButton.setDisable(true);
            nextButton.setDisable(true);
        }
    }

    private void status(String message, boolean error) {
        statusLabel.setText(message);
        statusLabel.setVisible(!message.isEmpty());
        statusLabel.setManaged(!message.isEmpty());
        statusLabel.getStyleClass().remove("status-error");
        if (error) statusLabel.getStyleClass().add("status-error");
    }

    private void openDetail(long id) {
        try {
            navigator.openModal("/fxml/invoice-history-detail.fxml", "Chi tiết hóa đơn", 760,
                    InvoiceHistoryDetailController.class, controller -> controller.configure(id));
        } catch (IOException | RuntimeException failure) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Không thể mở hóa đơn");
            alert.setHeaderText(null);
            alert.setContentText(UiErrors.message(failure));
            UiDialogs.style(alert, viewRoot);
            alert.showAndWait();
        }
    }
}
