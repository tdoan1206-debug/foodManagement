package com.foodmanagement.ui.controller;

import com.foodmanagement.model.Promotion;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.service.BusinessException;
import com.foodmanagement.service.PromotionService;
import com.foodmanagement.ui.AppNavigator;
import com.foodmanagement.ui.IconFactory;
import com.foodmanagement.ui.UiDialogs;
import com.foodmanagement.ui.UiErrors;
import com.foodmanagement.ui.UiTaskRunner;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.stage.WindowEvent;
import javafx.util.StringConverter;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.UnaryOperator;

/** Create and edit promotion dialog. */
public final class PromotionFormController {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);

    private final PromotionService promotions;
    private final SessionManager sessions;
    private final AppNavigator navigator;
    private boolean editMode;
    private boolean loading;
    private boolean saving;
    private boolean disposed;
    private boolean recordAvailable = true;
    private long promotionId;
    private Promotion originalPromotion;
    private Runnable onSaved = () -> { };
    private Window closeGuardWindow;

    @FXML private VBox dialogRoot;
    @FXML private Label titleLabel;
    @FXML private Label contextLabel;
    @FXML private TextField nameField;
    @FXML private TextField discountField;
    @FXML private Label discountSuffix;
    @FXML private DatePicker startsDatePicker;
    @FXML private TextField startsTimeField;
    @FXML private DatePicker endsDatePicker;
    @FXML private TextField endsTimeField;
    @FXML private CheckBox activeCheckBox;
    @FXML private Label messageLabel;
    @FXML private Button saveButton;
    @FXML private Button cancelButton;

    public PromotionFormController(PromotionService promotions, SessionManager sessions, AppNavigator navigator) {
        this.promotions = promotions;
        this.sessions = sessions;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        if (sessions.requireSession().role() != RoleCode.ADMIN) {
            throw new SecurityException("Bạn không có quyền quản lý khuyến mại.");
        }
        nameField.setTextFormatter(limitCodePoints(100));
        discountField.setTextFormatter(new TextFormatter<String>(change ->
                change.getControlNewText().matches("[0-9]{0,3}([.,][0-9]{0,2})?") ? change : null));
        startsDatePicker.setConverter(dateConverter());
        endsDatePicker.setConverter(dateConverter());
        discountSuffix.setText("%");
        saveButton.setGraphic(IconFactory.create(IconFactory.Name.CHECK));
        dialogRoot.sceneProperty().addListener((observable, oldScene, newScene) -> {
            if (newScene == null) return;
            newScene.windowProperty().addListener((windowObservable, oldWindow, newWindow) -> guardCloseWhileSaving(newWindow));
            guardCloseWhileSaving(newScene.getWindow());
        });
    }

    public void configureCreate(Runnable onSaved) {
        this.onSaved = onSaved;
        editMode = false;
        recordAvailable = true;
        originalPromotion = null;
        titleLabel.setText("Thêm khuyến mại");
        contextLabel.setText("Tạo chương trình giảm giá theo phần trăm và thời hạn đã chọn.");
        activeCheckBox.setSelected(false);
        updateDisabledState();
    }

    public void configureEdit(long id, Runnable onSaved) {
        this.onSaved = onSaved;
        editMode = true;
        promotionId = id;
        recordAvailable = false;
        titleLabel.setText("Chỉnh sửa khuyến mại");
        contextLabel.setText("Đang tải dữ liệu mới nhất trước khi chỉnh sửa.");
        loading = true;
        updateDisabledState();
        messageLabel.setText("Đang tải khuyến mại…");
        AtomicReference<Optional<Promotion>> loaded = new AtomicReference<>();
        UiTaskRunner.run(() -> loaded.set(promotions.findById(id)), () -> {
            if (disposed) return;
            loading = false;
            Optional<Promotion> current = loaded.get();
            if (current.isEmpty()) {
                recordAvailable = false;
                contextLabel.setText("Khuyến mại không còn tồn tại.");
                setError("Không tìm thấy khuyến mại. Hãy tải lại danh sách trước khi tiếp tục.");
                updateDisabledState();
                return;
            }
            populate(current.get());
            originalPromotion = current.get();
            recordAvailable = true;
            clearMessage();
            updateDisabledState();
        }, failure -> {
            if (disposed) return;
            loading = false;
            recordAvailable = false;
            contextLabel.setText("Không thể tải dữ liệu mới nhất.");
            setError(UiErrors.message(failure));
            updateDisabledState();
            redirectIfSessionEnded(failure);
        });
    }

    private void populate(Promotion promotion) {
        nameField.setText(promotion.name());
        discountField.setText(promotion.discountPercent().stripTrailingZeros().toPlainString().replace('.', ','));
        startsDatePicker.setValue(promotion.startsAt().toLocalDate());
        startsTimeField.setText(TIME_FORMAT.format(promotion.startsAt()));
        endsDatePicker.setValue(promotion.endsAt().toLocalDate());
        endsTimeField.setText(TIME_FORMAT.format(promotion.endsAt()));
        activeCheckBox.setSelected(promotion.active());
        contextLabel.setText("Cập nhật thông tin. Liên kết hiện có với món ăn sẽ được giữ nguyên.");
    }

    @FXML
    private void save() {
        if (loading || saving || !recordAvailable) return;
        String name = nameField.getText();
        if (name == null || name.isBlank()) {
            setError("Tên khuyến mại là bắt buộc.");
            nameField.requestFocus();
            return;
        }
        BigDecimal discount;
        try {
            String value = discountField.getText() == null ? "" : discountField.getText().strip();
            if (value.isEmpty()) throw new NumberFormatException();
            discount = new BigDecimal(value.replace(',', '.'));
        } catch (NumberFormatException exception) {
            setError("Mức giảm là bắt buộc và phải là số có tối đa 2 chữ số thập phân.");
            discountField.requestFocus();
            return;
        }
        if (discount.signum() <= 0 || discount.compareTo(new BigDecimal("100")) > 0
                || discount.scale() > 2) {
            setError("Mức giảm phải lớn hơn 0%, không vượt quá 100% và chỉ có tối đa 2 chữ số thập phân.");
            discountField.requestFocus();
            return;
        }

        LocalDateTime startsAt;
        LocalDateTime endsAt;
        try {
            startsAt = readDateTime(startsDatePicker, startsTimeField, "bắt đầu");
            endsAt = readDateTime(endsDatePicker, endsTimeField, "kết thúc");
        } catch (IllegalArgumentException exception) {
            setError(exception.getMessage());
            return;
        }
        if (!endsAt.isAfter(startsAt)) {
            setError("Thời gian kết thúc phải sau thời gian bắt đầu.");
            endsDatePicker.requestFocus();
            return;
        }

        boolean active = activeCheckBox.isSelected();
        saving = true;
        updateDisabledState();
        clearMessage();
        messageLabel.setText("Đang lưu…");
        UiTaskRunner.run(() -> {
            if (editMode) {
                Optional<Promotion> current = promotions.findById(promotionId);
                if (current.isEmpty()) throw new BusinessException(
                        "Khuyến mại không còn tồn tại. Hãy tải lại danh sách trước khi tiếp tục.");
                if (!current.get().equals(originalPromotion)) throw new BusinessException(
                        "Khuyến mại đã được thay đổi ở nơi khác. Hãy hủy và mở lại để tải dữ liệu mới nhất.");
                promotions.update(promotionId, name, discount, startsAt, endsAt, active);
            } else {
                promotions.create(name, discount, startsAt, endsAt, active);
            }
        }, () -> {
            if (disposed) return;
            saving = false;
            updateDisabledState();
            onSaved.run();
            close();
            showNotice(editMode ? "Khuyến mại đã được cập nhật." : "Khuyến mại đã được tạo.");
        }, failure -> {
            if (disposed) return;
            saving = false;
            updateDisabledState();
            if (!redirectIfSessionEnded(failure)) setError(UiErrors.message(failure));
        });
    }

    @FXML
    private void cancel() {
        if (!saving) close();
    }

    private static LocalDateTime readDateTime(DatePicker picker, TextField timeField, String caption) {
        String dateText = picker.getEditor().getText() == null ? "" : picker.getEditor().getText().strip();
        String timeText = timeField.getText() == null ? "" : timeField.getText().strip();
        if (dateText.isEmpty() || timeText.isEmpty()) {
            throw new IllegalArgumentException("Ngày và giờ " + caption + " là bắt buộc.");
        }
        try {
            LocalDate date = LocalDate.parse(dateText, DATE_FORMAT);
            LocalTime time = LocalTime.parse(timeText, TIME_FORMAT);
            return LocalDateTime.of(date, time);
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("Ngày phải theo định dạng dd/MM/yyyy và giờ theo định dạng HH:mm.");
        }
    }

    private static StringConverter<LocalDate> dateConverter() {
        return new StringConverter<>() {
            @Override
            public String toString(LocalDate date) {
                return date == null ? "" : DATE_FORMAT.format(date);
            }

            @Override
            public LocalDate fromString(String text) {
                if (text == null || text.isBlank()) return null;
                return LocalDate.parse(text.strip(), DATE_FORMAT);
            }
        };
    }

    private static TextFormatter<String> limitCodePoints(int maximum) {
        UnaryOperator<TextFormatter.Change> filter = change -> {
            String current = change.getControlText();
            String remaining = current.substring(0, change.getRangeStart())
                    + current.substring(change.getRangeEnd());
            int available = maximum - remaining.codePointCount(0, remaining.length());
            String inserted = change.getText();
            if (inserted.codePointCount(0, inserted.length()) > available) {
                int end = inserted.offsetByCodePoints(0, Math.max(0, available));
                change.setText(inserted.substring(0, end));
            }
            return change;
        };
        return new TextFormatter<>(filter);
    }

    private void guardCloseWhileSaving(Window window) {
        if (window == null || window == closeGuardWindow) return;
        closeGuardWindow = window;
        window.addEventFilter(WindowEvent.WINDOW_CLOSE_REQUEST, event -> {
            if (saving) event.consume();
        });
        window.addEventHandler(WindowEvent.WINDOW_HIDDEN, event -> disposed = true);
    }

    private void updateDisabledState() {
        boolean fieldsDisabled = loading || saving;
        nameField.setDisable(fieldsDisabled);
        discountField.setDisable(fieldsDisabled);
        startsDatePicker.setDisable(fieldsDisabled);
        startsTimeField.setDisable(fieldsDisabled);
        endsDatePicker.setDisable(fieldsDisabled);
        endsTimeField.setDisable(fieldsDisabled);
        activeCheckBox.setDisable(fieldsDisabled);
        saveButton.setDisable(fieldsDisabled || !recordAvailable);
        cancelButton.setDisable(saving);
        if (saving) {
            if (!dialogRoot.getStyleClass().contains("dialog-busy")) dialogRoot.getStyleClass().add("dialog-busy");
        } else {
            dialogRoot.getStyleClass().remove("dialog-busy");
        }
    }

    private void clearMessage() {
        messageLabel.getStyleClass().remove("status-error");
        messageLabel.getStyleClass().remove("status-success");
        messageLabel.setText("");
    }

    private void setError(String message) {
        messageLabel.setText(message);
        if (!messageLabel.getStyleClass().contains("status-error")) messageLabel.getStyleClass().add("status-error");
    }

    private boolean redirectIfSessionEnded(Throwable failure) {
        boolean securityFailure = false;
        for (Throwable current = failure; current != null; current = current.getCause()) {
            if (current instanceof SecurityException) {
                securityFailure = true;
                break;
            }
        }
        if (!securityFailure || sessions.isAuthenticated() || navigator == null) return false;
        close();
        try {
            navigator.showLogin();
        } catch (IOException exception) {
            setError(UiErrors.message(exception));
        }
        return true;
    }

    private void showNotice(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message);
        alert.setTitle("Đã lưu");
        alert.setHeaderText(null);
        UiDialogs.style(alert, saveButton);
        alert.showAndWait();
    }

    private void close() {
        if (dialogRoot.getScene() != null && dialogRoot.getScene().getWindow() != null) {
            dialogRoot.getScene().getWindow().hide();
        }
    }
}
