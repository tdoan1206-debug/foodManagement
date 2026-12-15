package com.foodmanagement.ui.controller;

import com.foodmanagement.model.InvoiceHistoryDetails;
import com.foodmanagement.model.OrderDetail;
import com.foodmanagement.model.PaymentMethod;
import com.foodmanagement.service.InvoiceHistoryService;
import com.foodmanagement.service.InvoicePdfException;
import com.foodmanagement.service.InvoicePdfService;
import com.foodmanagement.ui.InvoicePdfExportActions;
import com.foodmanagement.ui.InvoiceHistoryPresentation;
import com.foodmanagement.ui.UiErrors;
import com.foodmanagement.ui.UiTaskRunner;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.nio.file.Path;

import static com.foodmanagement.ui.InvoiceHistoryPresentation.column;

public final class InvoiceHistoryDetailController {
    private final InvoiceHistoryService history;
    private final InvoicePdfExportActions actions;
    private InvoiceHistoryDetails details;
    private long request;
    private boolean exporting;
    private Path exported;

    @FXML private VBox detailRoot;
    @FXML private VBox detailContent;
    @FXML private Label statusLabel;
    @FXML private ProgressIndicator loadingIndicator;
    @FXML private Label numberLabel;
    @FXML private Label paidAtLabel;
    @FXML private Label tableLabel;
    @FXML private Label cashierLabel;
    @FXML private Label methodLabel;
    @FXML private Label subtotalLabel;
    @FXML private Label discountLabel;
    @FXML private Label totalLabel;
    @FXML private VBox cashSection;
    @FXML private Label receivedLabel;
    @FXML private Label changeLabel;
    @FXML private TableView<OrderDetail> linesTable;
    @FXML private Button exportButton;
    @FXML private Button openButton;
    @FXML private Button closeButton;

    public InvoiceHistoryDetailController(InvoiceHistoryService history, InvoicePdfExportActions actions) {
        this.history = history;
        this.actions = actions;
    }

    @FXML private void initialize() {
        detailRoot.getStyleClass().add("history-detail-dialog");
        linesTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        linesTable.getColumns().addAll(
                column("Tên món", 130, 180, OrderDetail::foodNameSnapshot, false),
                column("Đơn giá", 95, 105, line -> InvoiceHistoryPresentation.money(line.unitPrice()), true),
                column("SL", 45, 50, line -> Integer.toString(line.quantity()), true),
                column("Thành tiền", 100, 115, line -> InvoiceHistoryPresentation.money(line.lineTotal()), true),
                column("Ghi chú", 90, 135, line -> line.note() == null || line.note().isBlank() ? "—" : line.note(), false));
        linesTable.setPlaceholder(new Label("Hóa đơn không có dòng món."));
        detailRoot.sceneProperty().addListener((o, old, scene) -> {
            if (old != null && scene == null) request++;
        });
    }

    public void configure(long invoiceId) {
        Window window = detailRoot.getScene().getWindow();
        if (window instanceof javafx.stage.Stage stage) {
            stage.setOnCloseRequest(event -> {
                if (exporting) event.consume();
            });
        }
        long current = ++request;
        busy(true, "Đang tải chi tiết hóa đơn…");
        UiTaskRunner.supply(() -> history.findById(invoiceId), result -> {
            if (current != request) return;
            busy(false, "");
            if (result.isEmpty()) {
                status("Không tìm thấy hóa đơn đã thanh toán.", true);
                return;
            }
            details = result.get();
            render();
            exportButton.setDisable(false);
        }, failure -> {
            if (current != request) return;
            busy(false, "");
            status(UiErrors.message(failure), true);
        });
    }

    private void render() {
        var invoice = details.details().invoice();
        numberLabel.setText(invoice.invoiceNumber());
        paidAtLabel.setText(InvoiceHistoryPresentation.date(invoice.paidAt()));
        tableLabel.setText(details.tableName());
        cashierLabel.setText(details.settledByName());
        methodLabel.setText(InvoiceHistoryPresentation.method(invoice.paymentMethod()));
        linesTable.setItems(FXCollections.observableArrayList(details.details().lines()));
        subtotalLabel.setText(InvoiceHistoryPresentation.money(invoice.subtotal()));
        discountLabel.setText(InvoiceHistoryPresentation.money(invoice.discountAmount()));
        totalLabel.setText(InvoiceHistoryPresentation.money(invoice.totalAmount()));
        boolean cash = invoice.paymentMethod() == PaymentMethod.CASH;
        show(cashSection, cash);
        if (cash) {
            receivedLabel.setText(InvoiceHistoryPresentation.money(invoice.amountReceived()));
            changeLabel.setText(InvoiceHistoryPresentation.money(invoice.changeAmount()));
        }
        show(detailContent, true);
    }

    @FXML private void exportPdf() {
        if (details == null || exporting) return;
        final Path destination;
        try {
            String name = InvoicePdfService.suggestedFileName(details.details());
            Path selected = actions.chooseDestination(detailRoot.getScene().getWindow(), name);
            if (selected == null) return;
            destination = PaymentDialogController.withPdfExtension(selected).toAbsolutePath().normalize();
        } catch (InvoicePdfException failure) {
            status(failure.getMessage(), true);
            return;
        } catch (RuntimeException failure) {
            status("Không thể chọn đường dẫn lưu PDF.", true);
            return;
        }
        exporting = true;
        busy(true, "Đang xuất PDF…");
        long current = ++request;
        long id = details.details().invoice().id();
        UiTaskRunner.supply(() -> history.exportPdf(id, destination), path -> {
            if (current != request) return;
            exporting = false;
            exported = path;
            busy(false, "Đã xuất hóa đơn PDF thành công.");
            show(openButton, true);
        }, failure -> {
            if (current != request) return;
            exporting = false;
            busy(false, "");
            status(failure instanceof InvoicePdfException pdf ? pdf.getMessage() : UiErrors.message(failure), true);
        });
    }

    @FXML private void openPdf() {
        if (exported == null || exporting) return;
        Path path = exported;
        openButton.setDisable(true);
        UiTaskRunner.run(() -> actions.openWithSystemApplication(path), () -> {
            openButton.setDisable(false);
            status("Đã mở tệp PDF.", false);
        }, failure -> {
            openButton.setDisable(false);
            status("Không thể mở PDF bằng ứng dụng mặc định.", true);
        });
    }

    @FXML private void close() {
        if (!exporting) detailRoot.getScene().getWindow().hide();
    }

    private void busy(boolean busy, String message) {
        if (exporting) {
            if (!detailRoot.getStyleClass().contains("dialog-busy")) detailRoot.getStyleClass().add("dialog-busy");
        } else {
            detailRoot.getStyleClass().remove("dialog-busy");
        }
        show(loadingIndicator, busy);
        exportButton.setDisable(busy || details == null);
        closeButton.setDisable(exporting);
        openButton.setDisable(busy);
        status(message, false);
    }

    private void status(String message, boolean error) {
        statusLabel.setText(message);
        statusLabel.getStyleClass().remove("status-error");
        if (error) statusLabel.getStyleClass().add("status-error");
        show(statusLabel, !message.isEmpty());
    }

    private static void show(javafx.scene.Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }
}
