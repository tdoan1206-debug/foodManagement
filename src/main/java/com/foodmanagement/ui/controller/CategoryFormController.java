package com.foodmanagement.ui.controller;

import com.foodmanagement.model.Category;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.service.CategoryService;
import com.foodmanagement.service.ImageLoader;
import com.foodmanagement.service.ImageStorageService;
import com.foodmanagement.ui.AppNavigator;
import com.foodmanagement.ui.IconFactory;
import com.foodmanagement.ui.UiDialogs;
import com.foodmanagement.ui.UiErrors;
import com.foodmanagement.ui.UiTaskRunner;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.image.ImageView;
import javafx.stage.FileChooser;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.stage.WindowEvent;

import java.io.IOException;
import java.io.File;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.UnaryOperator;

/** Create and edit category dialog. */
public final class CategoryFormController {
    private final CategoryService categories;
    private final SessionManager sessions;
    private final AppNavigator navigator;
    private final ImageStorageService imageStorage = new ImageStorageService();
    private final ImageLoader imageLoader = new ImageLoader(imageStorage);
    private boolean editMode;
    private boolean busy;
    private String selectedImagePath;
    private File pendingImage;
    private boolean imageWasCleared;
    private long categoryId;
    private Runnable onSaved = () -> { };

    @FXML private VBox dialogRoot;
    @FXML private Label titleLabel;
    @FXML private Label contextLabel;
    @FXML private TextField nameField;
    @FXML private TextArea descriptionField;
    @FXML private Label messageLabel;
    @FXML private Button saveButton;
    @FXML private Button cancelButton;
    @FXML private ImageView imagePreview;
    @FXML private Label imageFileLabel;
    @FXML private Button chooseImageButton;
    @FXML private Button clearImageButton;

    public CategoryFormController(CategoryService categories, SessionManager sessions, AppNavigator navigator) {
        this.categories = categories;
        this.sessions = sessions;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        nameField.setTextFormatter(limitCodePoints(80));
        descriptionField.setTextFormatter(limitCodePoints(255));
        saveButton.setGraphic(IconFactory.create(IconFactory.Name.CHECK));
        chooseImageButton.setGraphic(IconFactory.create(IconFactory.Name.CATEGORY));
        clearImageButton.setGraphic(IconFactory.create(IconFactory.Name.DELETE));
        imagePreview.setImage(imageLoader.loadCategory(null, 112, 84));
        dialogRoot.sceneProperty().addListener((observable, oldScene, newScene) -> {
            if (newScene == null) return;
            newScene.windowProperty().addListener((windowObservable, oldWindow, newWindow) -> guardCloseWhileSaving(newWindow));
            guardCloseWhileSaving(newScene.getWindow());
        });
    }

    public void configureCreate(Runnable onSaved) {
        this.onSaved = onSaved;
        editMode = false;
        titleLabel.setText("Thêm danh mục");
        contextLabel.setText("Tạo danh mục để phân loại món ăn và đồ uống.");
        selectedImagePath = null;
        pendingImage = null;
        imageWasCleared = false;
        showImage(null);
    }

    public void configureEdit(Category category, Runnable onSaved) {
        this.onSaved = onSaved;
        editMode = true;
        categoryId = category.id();
        titleLabel.setText("Chỉnh sửa danh mục");
        contextLabel.setText("Cập nhật tên hoặc mô tả danh mục.");
        nameField.setText(category.name());
        descriptionField.setText(category.description());
        selectedImagePath = category.imagePath();
        pendingImage = null;
        imageWasCleared = false;
        showImage(selectedImagePath);
    }

    @FXML
    private void save() {
        if (busy) return;
        String name = nameField.getText();
        String description = descriptionField.getText();
        String imagePath = imageWasCleared ? null : selectedImagePath;
        AtomicReference<String> savedImagePath = new AtomicReference<>(imagePath);
        setBusy(true);
        clearMessage();
        messageLabel.setText("Đang lưu…");
        UiTaskRunner.run(() -> {
            if (pendingImage != null) savedImagePath.set(imageStorage.store(pendingImage.toPath(), "categories"));
            if (editMode) categories.update(categoryId, name, description, savedImagePath.get());
            else categories.create(name, description, savedImagePath.get());
        }, () -> {
            setBusy(false);
            onSaved.run();
            close();
            showNotice(editMode ? "Danh mục đã được cập nhật." : "Danh mục đã được tạo.");
        }, failure -> {
            setBusy(false);
            if (failure instanceof SecurityException && !sessions.isAuthenticated()) {
                close();
                try {
                    navigator.showLogin();
                } catch (IOException exception) {
                    setError(UiErrors.message(exception));
                }
                return;
            }
            setError(UiErrors.message(failure));
            nameField.requestFocus();
        });
    }

    @FXML
    private void cancel() {
        if (!busy) close();
    }

    private static TextFormatter<String> limitCodePoints(int maximum) {
        UnaryOperator<TextFormatter.Change> filter = change -> {
            String current = change.getControlText();
            String remaining = current.substring(0, change.getRangeStart())
                    + current.substring(change.getRangeEnd());
            int available = maximum - remaining.codePointCount(0, remaining.length());
            String inserted = change.getText();
            int insertedCodePoints = inserted.codePointCount(0, inserted.length());
            if (insertedCodePoints > available) {
                int end = inserted.offsetByCodePoints(0, Math.max(0, available));
                change.setText(inserted.substring(0, end));
            }
            return change;
        };
        return new TextFormatter<>(filter);
    }

    private void guardCloseWhileSaving(Window window) {
        if (window == null) return;
        window.addEventFilter(WindowEvent.WINDOW_CLOSE_REQUEST, event -> {
            if (busy) event.consume();
        });
    }

    @FXML
    private void chooseImage() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Chọn ảnh danh mục");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                "Ảnh danh mục (*.png, *.jpg, *.jpeg, *.webp)", "*.png", "*.jpg", "*.jpeg", "*.webp"));
        Window owner = imagePreview.getScene() == null ? null : imagePreview.getScene().getWindow();
        File chosen = chooser.showOpenDialog(owner);
        if (chosen == null) return;
        try {
            imageStorage.validate(chosen.toPath());
            pendingImage = chosen;
            imageWasCleared = false;
            imagePreview.setImage(new javafx.scene.image.Image(chosen.toURI().toString(), 112, 84, true, true));
            imageFileLabel.setText(chosen.getName());
        } catch (Exception exception) {
            pendingImage = null;
            setError("Không thể dùng ảnh đã chọn: " + exception.getMessage());
        }
    }

    @FXML
    private void clearImage() {
        pendingImage = null;
        selectedImagePath = null;
        imageWasCleared = true;
        showImage(null);
    }

    private void showImage(String path) {
        imagePreview.setImage(imageLoader.loadCategory(editMode ? categoryId : 0, path, 112, 84));
        imageFileLabel.setText(path == null || path.isBlank() ? "Ảnh mặc định" : Path.of(path).getFileName().toString());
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
        descriptionField.setDisable(value);
        chooseImageButton.setDisable(value);
        clearImageButton.setDisable(value);
    }

    private void clearMessage() {
        messageLabel.getStyleClass().remove("status-error");
        messageLabel.getStyleClass().remove("status-success");
    }

    private void setError(String message) {
        messageLabel.setText(message);
        if (!messageLabel.getStyleClass().contains("status-error")) messageLabel.getStyleClass().add("status-error");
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
