package com.foodmanagement.ui.controller;

import com.foodmanagement.dao.InvoicePaymentException;
import com.foodmanagement.model.FoodOrder;
import com.foodmanagement.model.InvoiceDetails;
import com.foodmanagement.model.InvoicePdfMetadata;
import com.foodmanagement.model.OrderDetail;
import com.foodmanagement.model.OrderStatus;
import com.foodmanagement.model.OrderSummary;
import com.foodmanagement.model.PaymentMethod;
import com.foodmanagement.model.PaymentRequest;
import com.foodmanagement.service.BusinessException;
import com.foodmanagement.service.InvoicePdfException;
import com.foodmanagement.service.InvoicePdfService;
import com.foodmanagement.service.OrderService;
import com.foodmanagement.service.PaymentService;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.ui.InvoicePdfExportActions;
import com.foodmanagement.ui.JavaFxInvoicePdfExportActions;
import com.foodmanagement.ui.UiDialogs;
import com.foodmanagement.ui.UiErrors;
import com.foodmanagement.ui.UiTaskRunner;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Path;
import java.sql.SQLException;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/** Modal payment flow for an already-open POS order. */
public final class PaymentDialogController {
    private static final Pattern PLAIN_AMOUNT = Pattern.compile("\\d{1,12}(?:,\\d{1,2})?");
    private static final Pattern GROUPED_AMOUNT = Pattern.compile("\\d{1,3}(?:\\.\\d{3}){1,3}(?:,\\d{1,2})?");
    private static final DateTimeFormatter PAID_AT_FORMAT = DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm",
            Locale.forLanguageTag("vi-VN"));

    private final PaymentService payments;
    private final OrderService orders;
    private final SessionManager sessions;
    private final InvoicePdfService invoicePdfs;
    private final InvoicePdfExportActions invoicePdfExportActions;
    private long orderId;
    private Stage dialogStage;
    private Runnable onClosed = () -> { };
    private Consumer<InvoiceDetails> onPaid = ignored -> { };
    private Runnable onOrderUnavailable = () -> { };
    private OrderSummary quote;
    private Throwable lastPaymentFailure;
    private boolean configured;
    private boolean closed;
    private boolean quoteLoading;
    private boolean inFlight;
    private boolean reconciling;
    private boolean outcomeUnknown;
    private boolean quoteUnavailable;
    private boolean quoteChanged;
    private boolean success;
    private boolean blocked;
    private boolean actorInvalid;
    private boolean parentNotified;
    private int taskSequence;
    private int invoiceDetailsSequence;
    private int pdfExportSequence;
    private int pdfOpenSequence;
    private boolean invoiceDetailsExpanded;
    private boolean invoiceDetailsLoading;
    private boolean invoiceDetailsLoaded;
    private boolean pdfExporting;
    private boolean pdfOpening;
    private InvoiceDetails paidInvoice;
    private Path lastExportedPdf;
    private Window ownerWindow;

    @FXML private BorderPane paymentDialogRoot;
    @FXML private Label tableNameLabel;
    @FXML private Label orderIdLabel;
    @FXML private VBox quoteLoadingPane;
    @FXML private Label quoteLoadingLabel;
    @FXML private VBox quoteUnavailablePane;
    @FXML private Label quoteUnavailableLabel;
    @FXML private Button retryQuoteButton;
    @FXML private VBox paymentFormPane;
    @FXML private Label itemCountLabel;
    @FXML private Label subtotalLabel;
    @FXML private Label discountLabel;
    @FXML private Label totalLabel;
    @FXML private RadioButton cashMethodButton;
    @FXML private RadioButton transferMethodButton;
    @FXML private VBox cashPaymentPane;
    @FXML private TextField amountReceivedField;
    @FXML private Button exactAmountButton;
    @FXML private Label cashValidationLabel;
    @FXML private Label changeLabel;
    @FXML private Label transferInfoLabel;
    @FXML private VBox quoteChangedPane;
    @FXML private CheckBox confirmChangedQuoteCheckBox;
    @FXML private Label paymentMessageLabel;
    @FXML private VBox unknownPane;
    @FXML private Label unknownMessageLabel;
    @FXML private VBox successPane;
    @FXML private Label successInvoiceLabel;
    @FXML private Label successTotalLabel;
    @FXML private Label successMethodLabel;
    @FXML private Label successReceivedLabel;
    @FXML private Label successChangeLabel;
    @FXML private Button invoiceDetailsButton;
    @FXML private Button exportInvoicePdfButton;
    @FXML private Button openInvoicePdfButton;
    @FXML private VBox invoiceDetailsPane;
    @FXML private Label invoiceDetailsStatusLabel;
    @FXML private Label invoiceDetailNumberLabel;
    @FXML private Label invoiceDetailOrderLabel;
    @FXML private Label invoiceDetailTableLabel;
    @FXML private Label invoiceDetailPaidAtLabel;
    @FXML private Label invoiceDetailCashierLabel;
    @FXML private VBox invoiceLinesBox;
    @FXML private Label invoiceDetailSubtotalLabel;
    @FXML private Label invoiceDetailDiscountLabel;
    @FXML private Label invoiceDetailTotalLabel;
    @FXML private Label invoiceDetailMethodLabel;
    @FXML private Label invoiceDetailReceivedLabel;
    @FXML private Label invoiceDetailChangeLabel;
    @FXML private Label invoicePdfStatusLabel;
    @FXML private Label ownerRefreshLabel;
    @FXML private VBox blockedPane;
    @FXML private Label blockedMessageLabel;
    @FXML private Button cancelButton;
    @FXML private Button reconcileButton;
    @FXML private Button confirmButton;

    public PaymentDialogController(PaymentService payments, OrderService orders, SessionManager sessions) {
        this(payments, orders, sessions, new InvoicePdfService(), new JavaFxInvoicePdfExportActions());
    }

    public PaymentDialogController(PaymentService payments, OrderService orders, SessionManager sessions,
                                   InvoicePdfService invoicePdfs,
                                   InvoicePdfExportActions invoicePdfExportActions) {
        this.payments = payments;
        this.orders = orders;
        this.sessions = sessions;
        this.invoicePdfs = Objects.requireNonNull(invoicePdfs, "invoicePdfs");
        this.invoicePdfExportActions = Objects.requireNonNull(invoicePdfExportActions, "invoicePdfExportActions");
    }

    @FXML
    private void initialize() {
        ToggleGroup methods = new ToggleGroup();
        cashMethodButton.setToggleGroup(methods);
        transferMethodButton.setToggleGroup(methods);
        cashMethodButton.setSelected(true);
        cashMethodButton.selectedProperty().addListener((observable, oldValue, selected) -> updatePaymentForm());
        transferMethodButton.selectedProperty().addListener((observable, oldValue, selected) -> updatePaymentForm());
        amountReceivedField.textProperty().addListener((observable, oldValue, newValue) -> updateCashAmounts());
        confirmChangedQuoteCheckBox.selectedProperty().addListener(
                (observable, oldValue, selected) -> updateControls());
        setVisibleManaged(quoteUnavailablePane, false);
        setVisibleManaged(paymentFormPane, false);
        setVisibleManaged(unknownPane, false);
        setVisibleManaged(successPane, false);
        setVisibleManaged(blockedPane, false);
        setVisibleManaged(quoteChangedPane, false);
        setVisibleManaged(invoiceDetailsPane, false);
        setVisibleManaged(invoiceDetailsStatusLabel, false);
        setVisibleManaged(invoicePdfStatusLabel, false);
        setVisibleManaged(openInvoicePdfButton, false);
        updatePaymentForm();
        updateControls();
    }

    /** Called by the POS after the modal stage and its scene have been created. */
    public void configure(long orderId, String tableName, Runnable onClosed,
                          Consumer<InvoiceDetails> onPaid, Runnable onOrderUnavailable) {
        if (configured) throw new IllegalStateException("Payment dialog is already configured.");
        configured = true;
        this.orderId = orderId;
        this.onClosed = onClosed == null ? () -> { } : onClosed;
        this.onPaid = onPaid == null ? ignored -> { } : onPaid;
        this.onOrderUnavailable = onOrderUnavailable == null ? () -> { } : onOrderUnavailable;
        tableNameLabel.setText(tableName);
        orderIdLabel.setText("Đơn #" + orderId);
        if (paymentDialogRoot.getScene() != null
                && paymentDialogRoot.getScene().getWindow() instanceof Stage stage) {
            dialogStage = stage;
            ownerWindow = stage.getOwner();
            stage.setOnCloseRequest(event -> {
                if (inFlight || reconciling || outcomeUnknown) event.consume();
            });
            stage.setOnHidden(event -> {
                closed = true;
                taskSequence++;
                invoiceDetailsSequence++;
                pdfExportSequence++;
                pdfOpenSequence++;
                onClosed.run();
            });
        }
        loadQuote(null, false);
    }

    @FXML
    private void selectExactAmount() {
        if (quote == null || inFlight || quoteLoading || selectedMethod() != PaymentMethod.CASH) return;
        amountReceivedField.setText(toVndInput(quote.totalAmount()));
        amountReceivedField.positionCaret(amountReceivedField.getText().length());
    }

    @FXML
    private void retryQuote() {
        if (inFlight || reconciling || outcomeUnknown) return;
        loadQuote(quoteChanged ? new InvoicePaymentException(InvoicePaymentException.Reason.QUOTE_CHANGED)
                : null, quoteChanged);
    }

    @FXML
    private void cancelPayment() {
        if (inFlight || reconciling || outcomeUnknown || terminal()) return;
        closeDialog();
    }

    @FXML
    private void toggleInvoiceDetails() {
        if (!success || paidInvoice == null) return;
        invoiceDetailsExpanded = !invoiceDetailsExpanded;
        setVisibleManaged(invoiceDetailsPane, invoiceDetailsExpanded);
        invoiceDetailsButton.setText(invoiceDetailsExpanded ? "Ẩn chi tiết hóa đơn" : "Xem chi tiết hóa đơn");
        if (invoiceDetailsExpanded && !invoiceDetailsLoaded && !invoiceDetailsLoading) loadInvoiceDetails();
    }

    @FXML
    private void exportInvoicePdf() {
        if (!success || paidInvoice == null || pdfExporting) return;
        final String suggestedName;
        try {
            suggestedName = InvoicePdfService.suggestedFileName(paidInvoice);
        } catch (InvoicePdfException failure) {
            setPdfStatus(pdfFailureMessage(failure), true);
            return;
        }

        Path selected;
        try {
            selected = invoicePdfExportActions.chooseDestination(dialogStage, suggestedName);
        } catch (RuntimeException failure) {
            setPdfStatus("Không thể mở hộp thoại chọn nơi lưu.", true);
            return;
        }
        if (selected == null) return;

        final Path destination;
        try {
            destination = withPdfExtension(selected).toAbsolutePath().normalize();
        } catch (RuntimeException failure) {
            setPdfStatus("Đường dẫn lưu hóa đơn không hợp lệ.", true);
            return;
        }

        pdfExporting = true;
        setPdfStatus("Đang xuất PDF", false);
        updateControls();
        int request = ++pdfExportSequence;
        long invoiceId = paidInvoice.invoice().id();
        UiTaskRunner.run(() -> {
            InvoiceDetails authorized = payments.findInvoiceById(invoiceId)
                    .orElseThrow(() -> new BusinessException("Không tìm thấy hóa đơn."));
            invoicePdfs.write(authorized, destination);
        }, () -> {
            if (request != pdfExportSequence) return;
            pdfExporting = false;
            lastExportedPdf = destination;
            setPdfStatus("Đã xuất hóa đơn PDF thành công.", false);
            updateControls();
            showPdfExportNotice(destination);
        }, failure -> {
            if (request != pdfExportSequence) return;
            pdfExporting = false;
            setPdfStatus(pdfFailureMessage(failure), true);
            updateControls();
        });
    }

    @FXML
    private void openInvoicePdf() {
        if (lastExportedPdf != null && !pdfOpening) openPdf(lastExportedPdf);
    }

    private void loadInvoiceDetails() {
        if (paidInvoice == null || invoiceDetailsLoading) return;
        invoiceDetailsLoading = true;
        invoiceDetailsStatusLabel.setText("Đang tải hóa đơn");
        invoiceDetailsStatusLabel.getStyleClass().setAll("payment-details-note");
        setVisibleManaged(invoiceDetailsStatusLabel, true);
        int request = ++invoiceDetailsSequence;
        long invoiceId = paidInvoice.invoice().id();
        AtomicReference<InvoiceViewData> loaded = new AtomicReference<>();
        UiTaskRunner.run(() -> {
            InvoiceDetails authorized = payments.findInvoiceById(invoiceId)
                    .orElseThrow(() -> new BusinessException("Không tìm thấy hóa đơn."));
            InvoicePdfMetadata metadata = null;
            boolean metadataUnavailable = false;
            try {
                metadata = invoicePdfs.metadataFor(authorized);
            } catch (InvoicePdfException failure) {
                metadataUnavailable = true;
            }
            loaded.set(new InvoiceViewData(authorized, metadata, metadataUnavailable));
        }, () -> {
            if (!isCurrentInvoiceDetailsRequest(request)) return;
            invoiceDetailsLoading = false;
            renderInvoiceDetails(loaded.get());
        }, failure -> {
            if (!isCurrentInvoiceDetailsRequest(request)) return;
            invoiceDetailsLoading = false;
            invoiceDetailsStatusLabel.setText(UiErrors.message(failure));
            invoiceDetailsStatusLabel.getStyleClass().setAll("payment-details-note", "status-error");
            setVisibleManaged(invoiceDetailsStatusLabel, true);
            updateControls();
        });
        updateControls();
    }

    private void renderInvoiceDetails(InvoiceViewData view) {
        InvoiceDetails details = view.details();
        var invoice = details.invoice();
        invoiceDetailNumberLabel.setText(invoice.invoiceNumber());
        invoiceDetailOrderLabel.setText("Đơn #" + invoice.orderId());
        invoiceDetailTableLabel.setText(view.metadata() == null
                ? "Thông tin hiện không khả dụng" : view.metadata().tableName());
        invoiceDetailPaidAtLabel.setText(PAID_AT_FORMAT.format(invoice.paidAt()));
        invoiceDetailCashierLabel.setText(view.metadata() == null
                ? "Thông tin hiện không khả dụng" : view.metadata().settledByName());
        invoiceLinesBox.getChildren().clear();
        for (int index = 0; index < details.lines().size(); index++) {
            invoiceLinesBox.getChildren().add(invoiceLineRow(index + 1, details.lines().get(index)));
        }
        invoiceDetailSubtotalLabel.setText(formatVnd(invoice.subtotal()));
        invoiceDetailDiscountLabel.setText(formatVnd(invoice.discountAmount()));
        invoiceDetailTotalLabel.setText(formatVnd(invoice.totalAmount()));
        invoiceDetailMethodLabel.setText(paymentMethodLabel(invoice.paymentMethod()));
        invoiceDetailReceivedLabel.setText(formatVnd(invoice.amountReceived()));
        invoiceDetailChangeLabel.setText(formatVnd(invoice.changeAmount()));
        invoiceDetailsLoaded = true;
        if (view.metadataUnavailable()) {
            invoiceDetailsStatusLabel.setText(
                    "Không tải được thông tin bàn hoặc nhân viên; các số liệu hóa đơn vẫn được giữ nguyên.");
            invoiceDetailsStatusLabel.getStyleClass().setAll("payment-details-note");
            setVisibleManaged(invoiceDetailsStatusLabel, true);
        } else {
            invoiceDetailsStatusLabel.setText("");
            setVisibleManaged(invoiceDetailsStatusLabel, false);
        }
        updateControls();
    }

    private static HBox invoiceLineRow(int number, OrderDetail detail) {
        Label sequence = new Label(Integer.toString(number));
        sequence.setMinWidth(24);
        sequence.setPrefWidth(24);
        sequence.setAlignment(Pos.TOP_RIGHT);
        sequence.getStyleClass().add("invoice-line-sequence");

        Label name = new Label(detail.foodNameSnapshot());
        name.setWrapText(true);
        name.setMaxWidth(Double.MAX_VALUE);
        name.getStyleClass().add("invoice-line-name");
        HBox.setHgrow(name, Priority.ALWAYS);

        Label quantity = new Label(Integer.toString(detail.quantity()));
        quantity.setMinWidth(32);
        quantity.setPrefWidth(32);
        quantity.setAlignment(Pos.TOP_RIGHT);
        quantity.getStyleClass().add("invoice-line-number");

        Label unit = new Label(formatVnd(detail.unitPrice()));
        unit.setMinWidth(76);
        unit.setPrefWidth(76);
        unit.setAlignment(Pos.TOP_RIGHT);
        unit.getStyleClass().add("invoice-line-number");

        Label total = new Label(formatVnd(detail.lineTotal()));
        total.setMinWidth(76);
        total.setPrefWidth(76);
        total.setAlignment(Pos.TOP_RIGHT);
        total.getStyleClass().add("invoice-line-number");

        HBox row = new HBox(8, sequence, name, quantity, unit, total);
        row.setAlignment(Pos.TOP_LEFT);
        row.getStyleClass().add("invoice-line-row");
        return row;
    }

    private void showPdfExportNotice(Path pdfFile) {
        ButtonType open = new ButtonType("Mở PDF", ButtonBar.ButtonData.YES);
        ButtonType close = new ButtonType("Đóng", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert notice = new Alert(Alert.AlertType.INFORMATION);
        notice.setTitle("Hóa đơn PDF");
        notice.setHeaderText(null);
        notice.setContentText("Đã xuất hóa đơn PDF thành công.");
        notice.getButtonTypes().setAll(open, close);
        notice.getDialogPane().setId("invoicePdfExportNotice");
        if (ownerWindow != null && ownerWindow.isShowing()) notice.initOwner(ownerWindow);
        else if (!closed && dialogStage != null && dialogStage.isShowing()) notice.initOwner(dialogStage);
        UiDialogs.style(notice, null);
        Button openButton = (Button) notice.getDialogPane().lookupButton(open);
        openButton.getStyleClass().add("primary-button");
        Button closeButton = (Button) notice.getDialogPane().lookupButton(close);
        closeButton.getStyleClass().add("secondary-button");
        if (notice.showAndWait().orElse(close) == open) openPdf(pdfFile);
    }

    private void openPdf(Path pdfFile) {
        if (pdfOpening || pdfFile == null) return;
        pdfOpening = true;
        setPdfStatus("Đang mở PDF", false);
        updateControls();
        int request = ++pdfOpenSequence;
        UiTaskRunner.run(() -> invoicePdfExportActions.openWithSystemApplication(pdfFile), () -> {
            if (request != pdfOpenSequence) return;
            pdfOpening = false;
            setPdfStatus("Đã mở tệp PDF bằng ứng dụng mặc định.", false);
            updateControls();
        }, failure -> {
            if (request != pdfOpenSequence) return;
            pdfOpening = false;
            setPdfStatus("PDF đã được lưu nhưng không thể mở bằng ứng dụng mặc định.", true);
            updateControls();
        });
    }

    private void setPdfStatus(String message, boolean error) {
        if (invoicePdfStatusLabel == null) return;
        invoicePdfStatusLabel.setText(message);
        invoicePdfStatusLabel.getStyleClass().setAll("payment-pdf-status");
        if (error) invoicePdfStatusLabel.getStyleClass().add("status-error");
        setVisibleManaged(invoicePdfStatusLabel, !message.isBlank());
    }

    private static String pdfFailureMessage(Throwable failure) {
        if (failure instanceof InvoicePdfException pdfFailure) return pdfFailure.getMessage();
        return UiErrors.message(failure);
    }

    static Path withPdfExtension(Path path) {
        Objects.requireNonNull(path, "path");
        Path fileName = path.getFileName();
        if (fileName == null) throw new IllegalArgumentException("PDF file name is required.");
        String name = fileName.toString();
        if (name.toLowerCase(Locale.ROOT).endsWith(".pdf")) return path;
        return path.resolveSibling(name + ".pdf");
    }

    @FXML
    private void confirmPayment() {
        if (success || blocked) {
            closeDialog();
            return;
        }
        if (inFlight || quoteLoading || reconciling || outcomeUnknown || quoteUnavailable || !canConfirm()) return;

        if (!hasSalesSession()) {
            actorInvalid = true;
            paymentMessageLabel.setText("Phiên đăng nhập không còn hợp lệ. Hãy đăng nhập lại để tiếp tục.");
            paymentMessageLabel.getStyleClass().setAll("payment-message", "status-error");
            updateControls();
            return;
        }

        PaymentRequest request;
        try {
            request = createRequest(orderId, selectedMethod(), amountReceivedField.getText(), quote);
        } catch (IllegalArgumentException failure) {
            paymentMessageLabel.setText("Tiền khách đưa chưa hợp lệ. Hãy kiểm tra cách nhập số tiền.");
            paymentMessageLabel.getStyleClass().setAll("payment-message", "status-error");
            return;
        }

        lastPaymentFailure = null;
        inFlight = true;
        paymentMessageLabel.setText("Đang xác nhận thanh toán");
        paymentMessageLabel.getStyleClass().setAll("payment-message");
        updateControls();
        int requestSequence = ++taskSequence;
        AtomicReference<InvoiceDetails> result = new AtomicReference<>();
        UiTaskRunner.run(() -> result.set(payments.pay(request)), () -> {
            if (!isCurrent(requestSequence)) return;
            inFlight = false;
            showSuccess(result.get());
        }, failure -> {
            if (!isCurrent(requestSequence)) return;
            inFlight = false;
            handlePaymentFailure(failure, request.confirmedSummary());
        });
    }

    @FXML
    private void reconcilePayment() {
        if (reconciling || inFlight || !outcomeUnknown) return;
        reconcile(lastPaymentFailure, quote, true);
    }

    /** Called after the POS has queried table status following a successful payment. */
    public void ownerRefreshCompleted(boolean refreshed) {
        if (closed || !success) return;
        ownerRefreshLabel.setText(refreshed
                ? "Trạng thái bàn đã được làm mới"
                : "Thanh toán đã lưu. Không thể làm mới bàn; hãy dùng nút Làm mới ở POS");
        ownerRefreshLabel.getStyleClass().setAll("payment-refresh-status",
                refreshed ? "status-success" : "status-error");
    }

    static Optional<BigDecimal> parseCashAmount(String input) {
        if (input == null || input.isBlank()) return Optional.empty();
        String normalizedInput = input.strip();
        if (!PLAIN_AMOUNT.matcher(normalizedInput).matches()
                && !GROUPED_AMOUNT.matcher(normalizedInput).matches()) return Optional.empty();
        String normalized = normalizedInput.replace(".", "").replace(',', '.');
        try {
            BigDecimal amount = new BigDecimal(normalized);
            if (amount.signum() < 0 || amount.scale() > 2
                    || amount.compareTo(OrderSummary.MAX_INVOICE_SUBTOTAL) > 0) return Optional.empty();
            return Optional.of(amount);
        } catch (NumberFormatException failure) {
            return Optional.empty();
        }
    }

    static boolean isCashSufficient(String input, BigDecimal total) {
        return total != null && parseCashAmount(input)
                .map(amount -> amount.compareTo(total) >= 0).orElse(false);
    }

    static BigDecimal cashChange(BigDecimal received, BigDecimal total) {
        if (received == null || total == null || received.compareTo(total) < 0) {
            throw new IllegalArgumentException("Cash received must cover the order total.");
        }
        return received.subtract(total).setScale(2, RoundingMode.UNNECESSARY);
    }

    static PaymentRequest createRequest(long orderId, PaymentMethod method, String cashInput, OrderSummary quote) {
        if (method == null || quote == null || quote.order().id() != orderId) {
            throw new IllegalArgumentException("Payment request is missing its current quote.");
        }
        BigDecimal received = null;
        if (method == PaymentMethod.CASH) {
            received = parseCashAmount(cashInput).orElseThrow(
                    () -> new IllegalArgumentException("Cash amount is invalid."));
            if (received.compareTo(quote.totalAmount()) < 0) {
                throw new IllegalArgumentException("Cash amount is below the order total.");
            }
        }
        return new PaymentRequest(orderId, method, received, quote);
    }

    private void loadQuote(Throwable previousFailure, boolean forceConfirmation) {
        if (closed || inFlight || reconciling || outcomeUnknown) return;
        OrderSummary previousQuote = quote;
        quote = null;
        quoteLoading = true;
        quoteUnavailable = false;
        quoteChanged = false;
        quoteLoadingLabel.setText(previousFailure == null ? "Đang tải báo giá" : "Đang cập nhật báo giá");
        updateVisiblePanels();
        updateControls();
        int requestSequence = ++taskSequence;
        AtomicReference<OrderSummary> loaded = new AtomicReference<>();
        UiTaskRunner.run(() -> loaded.set(payments.quoteOrder(orderId)), () -> {
            if (!isCurrent(requestSequence)) return;
            quoteLoading = false;
            quote = loaded.get();
            quoteChanged = forceConfirmation
                    || (previousQuote != null && !previousQuote.equals(quote));
            confirmChangedQuoteCheckBox.setSelected(false);
            quoteChangedPane.setVisible(quoteChanged);
            quoteChangedPane.setManaged(quoteChanged);
            paymentMessageLabel.setText(quoteChanged
                    ? "Báo giá đã được cập nhật. Kiểm tra tổng tiền rồi xác nhận lại."
                    : previousFailure == null ? ""
                    : "Đơn vẫn mở và chưa ghi nhận hóa đơn. " + messageForFailure(previousFailure));
            if (previousFailure == null) paymentMessageLabel.getStyleClass().setAll("payment-message");
            else paymentMessageLabel.getStyleClass().setAll("payment-message", "status-error");
            if (quote.totalAmount().signum() == 0 && amountReceivedField.getText().isBlank()) {
                amountReceivedField.setText("0");
            }
            renderQuote();
            updateVisiblePanels();
            updatePaymentForm();
            updateControls();
        }, failure -> {
            if (!isCurrent(requestSequence)) return;
            quoteLoading = false;
            if (failure instanceof BusinessException) {
                verifyQuoteFailure(failure);
                return;
            }
            quoteUnavailable = true;
            quoteUnavailableLabel.setText(UiErrors.message(failure));
            if (previousFailure != null) {
                lastPaymentFailure = previousFailure;
                reconcile(previousFailure, previousQuote, true);
            } else {
                updateVisiblePanels();
                updateControls();
            }
        });
    }

    private void verifyQuoteFailure(Throwable failure) {
        reconciling = true;
        quoteUnavailable = false;
        quoteLoading = true;
        quoteLoadingLabel.setText("Đang kiểm tra trạng thái đơn hàng");
        updateVisiblePanels();
        updateControls();
        int requestSequence = ++taskSequence;
        AtomicReference<Reconciliation> result = new AtomicReference<>();
        UiTaskRunner.run(() -> result.set(new Reconciliation(
                payments.findInvoiceByOrderId(orderId), orders.findById(orderId))), () -> {
            if (!isCurrent(requestSequence)) return;
            reconciling = false;
            quoteLoading = false;
            Reconciliation state = result.get();
            if (state.invoice().isPresent()
                    && state.order().map(value -> value.status() == OrderStatus.PAID).orElse(false)) {
                showSuccess(state.invoice().orElseThrow());
                return;
            }
            if (state.invoice().isPresent()) {
                outcomeUnknown = true;
                unknownMessageLabel.setText("Đã có hóa đơn nhưng trạng thái đơn chưa khớp. Hãy đối soát lại.");
                updateVisiblePanels();
                updateControls();
                return;
            }
            if (state.order().map(value -> value.status() == OrderStatus.OPEN).orElse(false)) {
                quoteUnavailable = true;
                quoteUnavailableLabel.setText(UiErrors.message(failure));
            } else {
                blocked = true;
                blockedMessageLabel.setText(UiErrors.message(failure));
                notifyOrderUnavailable();
            }
            updateVisiblePanels();
            updateControls();
        }, readFailure -> {
            if (!isCurrent(requestSequence)) return;
            reconciling = false;
            quoteLoading = false;
            quoteUnavailable = true;
            quoteUnavailableLabel.setText(UiErrors.message(readFailure));
            updateVisiblePanels();
            updateControls();
        });
    }

    private void handlePaymentFailure(Throwable failure, OrderSummary submittedQuote) {
        lastPaymentFailure = failure;
        if (failure instanceof InvoicePaymentException paymentFailure) {
            switch (paymentFailure.reason()) {
                case INVALID_PAYMENT -> {
                    paymentMessageLabel.setText("Tiền khách đưa chưa đủ hoặc không hợp lệ. Hãy kiểm tra lại.");
                    paymentMessageLabel.getStyleClass().setAll("payment-message", "status-error");
                    updateCashAmounts();
                    updateControls();
                    return;
                }
                case ACTOR_NOT_FOUND, ACTOR_INACTIVE, ACTOR_ROLE_CHANGED -> {
                    actorInvalid = true;
                    paymentMessageLabel.setText(paymentFailure.getMessage());
                    paymentMessageLabel.getStyleClass().setAll("payment-message", "status-error");
                    updateControls();
                    return;
                }
                case QUOTE_CHANGED -> {
                    quote = submittedQuote;
                    loadQuote(paymentFailure, true);
                    return;
                }
                default -> { }
            }
        } else if (failure instanceof SecurityException || failure instanceof BusinessException) {
            if (failure instanceof SecurityException) actorInvalid = true;
            paymentMessageLabel.setText(UiErrors.message(failure));
            paymentMessageLabel.getStyleClass().setAll("payment-message", "status-error");
            updateControls();
            return;
        }
        reconcile(failure, submittedQuote, true);
    }

    private void reconcile(Throwable failure, OrderSummary referenceQuote, boolean unknownOutcome) {
        if (closed || reconciling) return;
        lastPaymentFailure = failure;
        outcomeUnknown = unknownOutcome;
        reconciling = true;
        quoteLoading = false;
        quoteUnavailable = false;
        quote = null;
        unknownMessageLabel.setText("Đang đối soát đơn hàng và hóa đơn");
        updateVisiblePanels();
        updateControls();
        int requestSequence = ++taskSequence;
        AtomicReference<Reconciliation> result = new AtomicReference<>();
        UiTaskRunner.run(() -> {
            Optional<InvoiceDetails> invoice = payments.findInvoiceByOrderId(orderId);
            Optional<FoodOrder> order = orders.findById(orderId);
            result.set(new Reconciliation(invoice, order));
        }, () -> {
            if (!isCurrent(requestSequence)) return;
            reconciling = false;
            Reconciliation state = result.get();
            if (state.invoice().isPresent() && state.order().map(value -> value.status() == OrderStatus.PAID)
                    .orElse(false)) {
                outcomeUnknown = false;
                showSuccess(state.invoice().orElseThrow());
                return;
            }
            if (state.invoice().isEmpty() && state.order().map(value -> value.status() == OrderStatus.OPEN)
                    .orElse(false)) {
                outcomeUnknown = false;
                quote = referenceQuote;
                loadQuote(failure, failure instanceof InvoicePaymentException paymentFailure
                        && paymentFailure.reason() == InvoicePaymentException.Reason.QUOTE_CHANGED);
                return;
            }
            if (state.invoice().isEmpty()) {
                outcomeUnknown = false;
                blocked = true;
                blockedMessageLabel.setText(failure == null
                        ? "Đơn hàng không còn mở để thanh toán. Trạng thái bàn đã được làm mới."
                        : messageForFailure(failure));
                notifyOrderUnavailable();
                updateVisiblePanels();
                updateControls();
                return;
            }
            // Invoice exists but order state does not confirm PAID; hold the dialog for another check.
            outcomeUnknown = true;
            unknownMessageLabel.setText("Đã tìm thấy hóa đơn nhưng trạng thái đơn chưa xác nhận PAID. Hãy đối soát lại.");
            updateVisiblePanels();
            updateControls();
        }, reconcileFailure -> {
            if (!isCurrent(requestSequence)) return;
            reconciling = false;
            outcomeUnknown = true;
            unknownMessageLabel.setText("Chưa xác định được kết quả thanh toán. Không thử lại; hãy kiểm tra trạng thái.");
            updateVisiblePanels();
            updateControls();
        });
    }

    private void showSuccess(InvoiceDetails invoice) {
        if (invoice == null || success) return;
        quoteLoading = false;
        inFlight = false;
        reconciling = false;
        outcomeUnknown = false;
        quoteUnavailable = false;
        success = true;
        paidInvoice = invoice;
        invoiceDetailsExpanded = false;
        invoiceDetailsLoading = false;
        invoiceDetailsLoaded = false;
        lastExportedPdf = null;
        invoiceLinesBox.getChildren().clear();
        invoiceDetailsStatusLabel.setText("");
        setVisibleManaged(invoiceDetailsPane, false);
        setVisibleManaged(invoiceDetailsStatusLabel, false);
        setVisibleManaged(openInvoicePdfButton, false);
        setPdfStatus("", false);
        invoiceDetailsButton.setText("Xem chi tiết hóa đơn");
        successInvoiceLabel.setText(invoice.invoice().invoiceNumber());
        successTotalLabel.setText(formatVnd(invoice.invoice().totalAmount()));
        successMethodLabel.setText(invoice.invoice().paymentMethod() == PaymentMethod.CASH
                ? "Tiền mặt" : "Chuyển khoản mô phỏng");
        successReceivedLabel.setText(formatVnd(invoice.invoice().amountReceived()));
        successChangeLabel.setText(formatVnd(invoice.invoice().changeAmount()));
        ownerRefreshLabel.setText("Đang làm mới trạng thái bàn");
        ownerRefreshLabel.getStyleClass().setAll("payment-refresh-status");
        updateVisiblePanels();
        updateControls();
        if (!parentNotified) {
            parentNotified = true;
            try {
                onPaid.accept(invoice);
            } catch (RuntimeException failure) {
                ownerRefreshCompleted(false);
            }
        }
    }

    private void updatePaymentForm() {
        if (cashPaymentPane == null) return;
        boolean cash = selectedMethod() == PaymentMethod.CASH;
        setVisibleManaged(cashPaymentPane, cash);
        setVisibleManaged(transferInfoLabel, !cash);
        updateCashAmounts();
        updateControls();
    }

    private void updateCashAmounts() {
        if (amountReceivedField == null || cashValidationLabel == null || changeLabel == null) return;
        if (quote == null || selectedMethod() != PaymentMethod.CASH) {
            cashValidationLabel.setText("");
            changeLabel.setText("—");
            changeLabel.getStyleClass().setAll("payment-change-value");
            updateControls();
            return;
        }
        Optional<BigDecimal> parsed = parseCashAmount(amountReceivedField.getText());
        if (parsed.isEmpty()) {
            cashValidationLabel.setText(amountReceivedField.getText().isBlank()
                    ? "Nhập tiền khách đưa hoặc chọn Vừa đủ"
                    : "Nhập số tiền hợp lệ, tối đa 12 chữ số nguyên và 2 chữ số lẻ");
            cashValidationLabel.getStyleClass().setAll("payment-input-hint", "status-error");
            changeLabel.setText("—");
        } else if (parsed.get().compareTo(quote.totalAmount()) < 0) {
            BigDecimal remaining = quote.totalAmount().subtract(parsed.get());
            cashValidationLabel.setText("Còn thiếu " + formatVnd(remaining));
            cashValidationLabel.getStyleClass().setAll("payment-input-hint", "status-error");
            changeLabel.setText("—");
        } else {
            cashValidationLabel.setText("Dùng dấu phẩy cho phần lẻ; có thể nhóm hàng nghìn bằng dấu chấm");
            cashValidationLabel.getStyleClass().setAll("payment-input-hint");
            changeLabel.setText(formatVnd(cashChange(parsed.get(), quote.totalAmount())));
        }
        changeLabel.getStyleClass().setAll("payment-change-value");
        updateControls();
    }

    private void renderQuote() {
        long quantity = quote.lines().stream().mapToLong(line -> line.detail().quantity()).sum();
        itemCountLabel.setText(quote.lines().size() + " món · " + quantity + " phần");
        subtotalLabel.setText(formatVnd(quote.subtotal()));
        discountLabel.setText(quote.discountAmount().signum() == 0
                ? formatVnd(quote.discountAmount()) : "−" + formatVnd(quote.discountAmount()));
        totalLabel.setText(formatVnd(quote.totalAmount()));
    }

    private boolean canConfirm() {
        if (quote == null || quoteLoading || quoteUnavailable || inFlight || reconciling || outcomeUnknown
                || blocked || success || actorInvalid) return false;
        if (quoteChanged && !confirmChangedQuoteCheckBox.isSelected()) return false;
        return selectedMethod() == PaymentMethod.TRANSFER_SIMULATED
                || isCashSufficient(amountReceivedField.getText(), quote.totalAmount());
    }

    private boolean hasSalesSession() {
        return sessions != null && sessions.current().map(session -> session.role() == RoleCode.ADMIN
                || session.role() == RoleCode.STAFF).orElse(false);
    }

    private void updateVisiblePanels() {
        if (paymentFormPane == null) return;
        boolean showLoading = quoteLoading || (quote == null && !quoteUnavailable && !outcomeUnknown
                && !success && !blocked);
        setVisibleManaged(quoteLoadingPane, showLoading);
        setVisibleManaged(quoteUnavailablePane, quoteUnavailable);
        setVisibleManaged(paymentFormPane, quote != null && !success && !blocked && !outcomeUnknown);
        setVisibleManaged(unknownPane, outcomeUnknown);
        setVisibleManaged(successPane, success);
        setVisibleManaged(blockedPane, blocked);
        quoteChangedPane.setVisible(quoteChanged && quote != null && !success && !blocked);
        quoteChangedPane.setManaged(quoteChanged && quote != null && !success && !blocked);
    }

    private void updateControls() {
        if (confirmButton == null) return;
        boolean locked = inFlight || reconciling || outcomeUnknown;
        if (paymentDialogRoot != null) {
            if (locked) {
                if (!paymentDialogRoot.getStyleClass().contains("dialog-busy")) {
                    paymentDialogRoot.getStyleClass().add("dialog-busy");
                }
            } else {
                paymentDialogRoot.getStyleClass().remove("dialog-busy");
            }
        }
        boolean isTerminal = success || blocked;
        confirmButton.setText(success || blocked ? "Đóng" : "Xác nhận thanh toán");
        confirmButton.setVisible(!outcomeUnknown && (!quoteUnavailable || blocked));
        confirmButton.setManaged(confirmButton.isVisible());
        confirmButton.setDisable(locked || (!isTerminal && !canConfirm()));
        cancelButton.setVisible(!isTerminal && !outcomeUnknown);
        cancelButton.setManaged(cancelButton.isVisible());
        cancelButton.setDisable(locked);
        reconcileButton.setVisible(outcomeUnknown);
        reconcileButton.setManaged(outcomeUnknown);
        reconcileButton.setDisable(reconciling);

        boolean editLocked = locked || quoteLoading || quoteUnavailable || isTerminal;
        if (invoiceDetailsButton != null) {
            invoiceDetailsButton.setDisable(!success || invoiceDetailsLoading);
            exportInvoicePdfButton.setDisable(!success || pdfExporting);
            boolean canOpenPdf = success && lastExportedPdf != null;
            setVisibleManaged(openInvoicePdfButton, canOpenPdf);
            openInvoicePdfButton.setDisable(!canOpenPdf || pdfOpening);
        }
        if (cashMethodButton != null) {
            cashMethodButton.setDisable(editLocked);
            transferMethodButton.setDisable(editLocked);
            amountReceivedField.setDisable(editLocked || selectedMethod() != PaymentMethod.CASH);
            exactAmountButton.setDisable(editLocked || selectedMethod() != PaymentMethod.CASH || quote == null);
            confirmChangedQuoteCheckBox.setDisable(editLocked);
        }
    }

    private void notifyOrderUnavailable() {
        if (parentNotified) return;
        parentNotified = true;
        try {
            onOrderUnavailable.run();
        } catch (RuntimeException ignored) {
            // The dialog still reports the backend state; the POS has a manual refresh action.
        }
    }

    private String messageForFailure(Throwable failure) {
        if (failure instanceof InvoicePaymentException paymentFailure) return paymentFailure.getMessage();
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql) {
                if (sql.getErrorCode() == 1213 || "40001".equals(sql.getSQLState())) {
                    return "Giao dịch gặp xung đột khóa và đã được hoàn tác. Có thể kiểm tra lại rồi thử lại.";
                }
                if (sql.getErrorCode() == 1205 || "41000".equals(sql.getSQLState())) {
                    return "Giao dịch chờ khóa quá lâu. Đơn vẫn mở để bạn kiểm tra và thử lại.";
                }
            }
        }
        return UiErrors.message(failure);
    }

    private boolean isCurrent(int sequence) {
        return !closed && taskSequence == sequence;
    }

    private boolean isCurrentInvoiceDetailsRequest(int sequence) {
        return !closed && invoiceDetailsSequence == sequence;
    }

    private boolean terminal() {
        return success || blocked;
    }

    private PaymentMethod selectedMethod() {
        return transferMethodButton != null && transferMethodButton.isSelected()
                ? PaymentMethod.TRANSFER_SIMULATED : PaymentMethod.CASH;
    }

    private static String paymentMethodLabel(PaymentMethod method) {
        return method == PaymentMethod.CASH ? "Tiền mặt" : "Chuyển khoản mô phỏng";
    }

    private void closeDialog() {
        if (dialogStage != null && !inFlight && !reconciling && !outcomeUnknown) dialogStage.close();
    }

    private static void setVisibleManaged(javafx.scene.Node node, boolean visible) {
        if (node == null) return;
        node.setVisible(visible);
        node.setManaged(visible);
    }

    private static String toVndInput(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.UNNECESSARY).stripTrailingZeros()
                .toPlainString().replace('.', ',');
    }

    private static String formatVnd(BigDecimal amount) {
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.forLanguageTag("vi-VN"));
        DecimalFormat format = new DecimalFormat("#,##0.##' ₫'", symbols);
        format.setRoundingMode(RoundingMode.UNNECESSARY);
        return format.format(amount);
    }

    private record Reconciliation(Optional<InvoiceDetails> invoice, Optional<FoodOrder> order) { }

    private record InvoiceViewData(InvoiceDetails details, InvoicePdfMetadata metadata,
                                   boolean metadataUnavailable) { }
}
