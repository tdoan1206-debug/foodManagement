package com.foodmanagement.ui.controller;

import com.foodmanagement.model.RestaurantTable;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.service.RestaurantTableService;
import com.foodmanagement.ui.AppNavigator;
import com.foodmanagement.ui.IconFactory;
import com.foodmanagement.ui.UiErrors;
import com.foodmanagement.ui.UiTaskRunner;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.stage.WindowEvent;

import java.io.IOException;
import java.util.function.UnaryOperator;

/** Shared create and edit dialog for restaurant tables. */
public final class RestaurantTableFormController {
    private final RestaurantTableService tables;
    private final SessionManager sessions;
    private final AppNavigator navigator;
    private boolean editMode;
    private boolean busy;
    private long tableId;
    private Runnable onSaved = () -> { };

    @FXML private VBox dialogRoot;
    @FXML private Label titleLabel;
    @FXML private Label contextLabel;
    @FXML private TextField nameField;
    @FXML private TextField capacityField;
    @FXML private TextArea noteField;
    @FXML private Label nameErrorLabel;
    @FXML private Label capacityErrorLabel;
    @FXML private Label noteErrorLabel;
    @FXML private Label messageLabel;
    @FXML private Button saveButton;
    @FXML private Button cancelButton;

    public RestaurantTableFormController(RestaurantTableService tables, SessionManager sessions,
                                         AppNavigator navigator) {
        this.tables = tables;
        this.sessions = sessions;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        nameField.setTextFormatter(limitCodePoints(50));
        capacityField.setTextFormatter(new TextFormatter<String>(change ->
                change.getControlNewText().matches("\\d{0,3}") ? change : null));
        noteField.setTextFormatter(limitCodePoints(255));
        saveButton.setGraphic(IconFactory.create(IconFactory.Name.CHECK));
        nameField.textProperty().addListener((observable, oldValue, newValue) -> clearFieldError(nameErrorLabel));
        capacityField.textProperty().addListener((observable, oldValue, newValue) -> clearFieldError(capacityErrorLabel));
        noteField.textProperty().addListener((observable, oldValue, newValue) -> clearFieldError(noteErrorLabel));
        dialogRoot.sceneProperty().addListener((observable, oldScene, newScene) -> {
            if (newScene == null) return;
            newScene.windowProperty().addListener((windowObservable, oldWindow, newWindow) -> guardCloseWhileSaving(newWindow));
            guardCloseWhileSaving(newScene.getWindow());
        });
    }

    public void configureCreate(Runnable onSaved) {
        this.onSaved = onSaved == null ? () -> { } : onSaved;
        editMode = false;
        titleLabel.setText("Thêm bàn");
        contextLabel.setText("Nhập thông tin bàn mới. Bàn sẽ được tạo ở trạng thái hoạt động.");
        nameField.clear();
        capacityField.clear();
        noteField.clear();
    }

    public void configureEdit(RestaurantTable table, Runnable onSaved) {
        this.onSaved = onSaved == null ? () -> { } : onSaved;
        editMode = true;
        tableId = table.id();
        titleLabel.setText("Chỉnh sửa bàn");
        contextLabel.setText("Cập nhật thông tin bàn. Trạng thái phục vụ và lịch sử đơn hàng được giữ nguyên.");
        nameField.setText(table.name());
        capacityField.setText(Integer.toString(table.capacity()));
        noteField.setText(table.note());
    }

    @FXML
    private void save() {
        if (busy) return;
        if (sessions.current().map(session -> session.role() == RoleCode.ADMIN).orElse(false) == false) {
            setMessageError("Bạn không có quyền thay đổi thông tin bàn.");
            return;
        }
        clearErrors();
        String name = nameField.getText() == null ? "" : nameField.getText().strip();
        if (name.isEmpty()) {
            setFieldError(nameErrorLabel, "Nhập tên bàn.");
            nameField.requestFocus();
            return;
        }
        int capacity;
        try {
            capacity = Integer.parseInt(capacityField.getText());
        } catch (NumberFormatException exception) {
            setFieldError(capacityErrorLabel, "Nhập sức chứa bằng số nguyên từ 1 đến 100.");
            capacityField.requestFocus();
            return;
        }
        if (capacity < 1 || capacity > 100) {
            setFieldError(capacityErrorLabel, "Sức chứa phải từ 1 đến 100 người.");
            capacityField.requestFocus();
            return;
        }
        String note = noteField.getText();
        setBusy(true);
        clearMessage();
        messageLabel.setText("Đang lưu…");
        UiTaskRunner.run(() -> {
            if (editMode) tables.update(tableId, name, capacity, note);
            else tables.create(name, capacity, note);
        }, () -> {
            setBusy(false);
            close();
            onSaved.run();
        }, failure -> {
            setBusy(false);
            if (hasSecurityFailure(failure) && !sessions.isAuthenticated()) {
                close();
                try {
                    navigator.showLogin();
                } catch (IOException exception) {
                    setMessageError(UiErrors.message(exception));
                }
                return;
            }
            showValidationOrGeneralError(failure);
        });
    }

    @FXML
    private void cancel() {
        if (!busy) close();
    }

    private void showValidationOrGeneralError(Throwable failure) {
        String message = UiErrors.message(failure);
        if (message.startsWith("Tên bàn")) setFieldError(nameErrorLabel, message);
        else if (message.startsWith("Sức chứa")) setFieldError(capacityErrorLabel, message);
        else if (message.startsWith("Ghi chú")) setFieldError(noteErrorLabel, message);
        else setMessageError(message);
    }

    private void setBusy(boolean value) {
        busy = value;
        if (value) {
            if (!dialogRoot.getStyleClass().contains("dialog-busy")) dialogRoot.getStyleClass().add("dialog-busy");
        } else {
            dialogRoot.getStyleClass().remove("dialog-busy");
        }
        saveButton.setDisable(value);
        cancelButton.setDisable(value);
        nameField.setDisable(value);
        capacityField.setDisable(value);
        noteField.setDisable(value);
    }

    private void clearErrors() {
        clearFieldError(nameErrorLabel);
        clearFieldError(capacityErrorLabel);
        clearFieldError(noteErrorLabel);
        clearMessage();
    }

    private static void clearFieldError(Label label) {
        label.setText("");
        label.setVisible(false);
        label.setManaged(false);
    }

    private void setFieldError(Label label, String message) {
        label.setText(message);
        label.setVisible(true);
        label.setManaged(true);
    }

    private void clearMessage() {
        messageLabel.getStyleClass().remove("status-error");
        messageLabel.getStyleClass().remove("status-success");
        messageLabel.setText("");
    }

    private void setMessageError(String message) {
        messageLabel.setText(message);
        if (!messageLabel.getStyleClass().contains("status-error")) messageLabel.getStyleClass().add("status-error");
    }

    private void guardCloseWhileSaving(Window window) {
        if (window == null) return;
        window.addEventFilter(WindowEvent.WINDOW_CLOSE_REQUEST, event -> {
            if (busy) event.consume();
        });
    }

    private void close() {
        if (dialogRoot.getScene() != null && dialogRoot.getScene().getWindow() != null) {
            dialogRoot.getScene().getWindow().hide();
        }
    }

    private static boolean hasSecurityFailure(Throwable failure) {
        for (Throwable current = failure; current != null; current = current.getCause()) {
            if (current instanceof SecurityException) return true;
        }
        return false;
    }

    private static TextFormatter<String> limitCodePoints(int maximum) {
        UnaryOperator<TextFormatter.Change> filter = change -> {
            String current = change.getControlText();
            String remaining = current.substring(0, change.getRangeStart()) + current.substring(change.getRangeEnd());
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
}
