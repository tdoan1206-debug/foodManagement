package com.foodmanagement.ui.controller;

import com.foodmanagement.model.Category;
import com.foodmanagement.model.Food;
import com.foodmanagement.model.Promotion;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.service.FoodService;
import com.foodmanagement.service.ImageLoader;
import com.foodmanagement.service.ImageStorageService;
import com.foodmanagement.ui.AppNavigator;
import com.foodmanagement.ui.IconFactory;
import com.foodmanagement.ui.UiDialogs;
import com.foodmanagement.ui.UiErrors;
import com.foodmanagement.ui.UiTaskRunner;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.Tooltip;
import javafx.scene.image.ImageView;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.stage.WindowEvent;
import javafx.stage.FileChooser;
import java.io.File;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.UnaryOperator;

/** Create and edit food dialog. */
public final class FoodFormController {
    private final FoodService foods;
    private final SessionManager sessions;
    private final AppNavigator navigator;
    private final ImageStorageService imageStorage = new ImageStorageService();
    private final ImageLoader imageLoader = new ImageLoader(imageStorage);
    private boolean editMode;
    private boolean busy;
    private boolean saving;
    private boolean optionsLoaded;
    private boolean disposed;
    private Window closeGuardWindow;
    private long foodId;
    private Food originalFood;
    private Runnable onSaved = () -> { };

    @FXML private VBox dialogRoot;
    @FXML private Label titleLabel;
    @FXML private Label contextLabel;
    @FXML private TextField nameField;
    @FXML private ComboBox<CategoryChoice> categoryCombo;
    @FXML private TextField priceField;
    @FXML private TextArea descriptionField;
    @FXML private ImageView imagePreview;
    @FXML private Label imageFileLabel;
    @FXML private Button chooseImageButton;
    @FXML private Button clearImageButton;
    @FXML private ComboBox<PromotionChoice> promotionCombo;
    @FXML private CheckBox availableCheckBox;
    @FXML private Label messageLabel;
    @FXML private Button saveButton;
    @FXML private Button cancelButton;

    public FoodFormController(FoodService foods, SessionManager sessions, AppNavigator navigator) {
        this.foods = foods;
        this.sessions = sessions;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        nameField.setTextFormatter(limitCodePoints(120));
        descriptionField.setTextFormatter(limitCodePoints(500));
        priceField.setTextFormatter(new TextFormatter<String>(change ->
                change.getControlNewText().matches("[0-9]{0,20}(\\.[0-9]{0,2})?") ? change : null));
        saveButton.setGraphic(IconFactory.create(IconFactory.Name.CHECK));
        chooseImageButton.setGraphic(IconFactory.create(IconFactory.Name.FOOD));
        clearImageButton.setGraphic(IconFactory.create(IconFactory.Name.DELETE));
        imagePreview.setImage(imageLoader.loadFood(null, 112, 84));
        dialogRoot.sceneProperty().addListener((observable, oldScene, newScene) -> {
            if (newScene == null) return;
            newScene.windowProperty().addListener((windowObservable, oldWindow, newWindow) -> guardCloseWhileSaving(newWindow));
            guardCloseWhileSaving(newScene.getWindow());
        });
    }

    public void configureCreate(Runnable onSaved) {
        this.onSaved = onSaved;
        editMode = false;
        titleLabel.setText("Thêm món ăn");
        contextLabel.setText("Tạo món ăn mới trong một danh mục hiện có.");
        availableCheckBox.setSelected(true);
        loadOptions();
    }

    public void configureEdit(Food food, Runnable onSaved) {
        this.onSaved = onSaved;
        editMode = true;
        originalFood = food;
        foodId = food.id();
        titleLabel.setText("Chỉnh sửa món ăn");
        contextLabel.setText("Cập nhật thông tin món. Trạng thái món chỉ thay đổi khi bạn lưu hoặc dùng thao tác riêng.");
        nameField.setText(food.name());
        priceField.setText(food.price().toPlainString());
        descriptionField.setText(food.description());
        selectedImagePath = food.imagePath();
        imageWasCleared = false;
        showImage(food.imagePath());
        availableCheckBox.setSelected(food.available());
        loadOptions();
    }

    private void loadOptions() {
        if (!sessions.current().map(session -> session.role() == RoleCode.ADMIN).orElse(false)) {
            setError("Bạn không có quyền quản lý món ăn.");
            saveButton.setDisable(true);
            return;
        }
        setBusy(true);
        messageLabel.setText("Đang tải danh mục và khuyến mại…");
        AtomicReference<FormOptions> loaded = new AtomicReference<>();
        UiTaskRunner.run(() -> loaded.set(new FormOptions(foods.findCategories(), foods.findPromotions(),
                foods.findUsablePromotions())), () -> {
            if (disposed) return;
            populateOptions(loaded.get());
            optionsLoaded = true;
            setBusy(false);
            clearMessage();
        }, failure -> {
            if (disposed) return;
            setBusy(false);
            setError(UiErrors.message(failure));
            redirectIfSessionEnded(failure);
        });
    }

    private void populateOptions(FormOptions options) {
        List<CategoryChoice> categoryChoices = new ArrayList<>();
        for (Category category : options.categories()) {
            categoryChoices.add(new CategoryChoice(category,
                    category.name() + (category.active() ? "" : " (Ngừng sử dụng)")));
        }
        categoryCombo.setItems(FXCollections.observableArrayList(categoryChoices));
        if (editMode && originalFood != null) {
            categoryCombo.getSelectionModel().select(categoryChoices.stream()
                    .filter(choice -> choice.category().id() == originalFood.categoryId()).findFirst().orElse(null));
        }

        Set<Long> usableIds = new HashSet<>();
        for (Promotion promotion : options.usablePromotions()) usableIds.add(promotion.id());
        List<PromotionChoice> promotionChoices = new ArrayList<>();
        promotionChoices.add(new PromotionChoice(null, "Không áp dụng khuyến mại", true));
        for (Promotion promotion : options.usablePromotions()) {
            promotionChoices.add(new PromotionChoice(promotion, promotion.name() + " (đang áp dụng được)", true));
        }
        if (editMode && originalFood != null && originalFood.promotionId() != null
                && !usableIds.contains(originalFood.promotionId())) {
            options.promotions().stream().filter(promotion -> promotion.id() == originalFood.promotionId())
                    .findFirst().ifPresent(promotion -> promotionChoices.add(new PromotionChoice(
                            promotion, promotion.name() + " (" + promotionStatus(promotion) + ")", false)));
        }
        promotionCombo.setItems(FXCollections.observableArrayList(promotionChoices));
        PromotionChoice selected = editMode && originalFood != null && originalFood.promotionId() != null
                ? promotionChoices.stream().filter(choice -> choice.promotion() != null
                        && choice.promotion().id() == originalFood.promotionId()).findFirst().orElse(promotionChoices.get(0))
                : promotionChoices.get(0);
        promotionCombo.getSelectionModel().select(selected);
    }

    private static String promotionStatus(Promotion promotion) {
        if (!promotion.active()) return "ngừng hoạt động";
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(promotion.startsAt())) return "chưa đến thời gian áp dụng";
        if (!now.isBefore(promotion.endsAt())) return "đã hết hạn";
        return "không còn hiệu lực";
    }

    @FXML
    private void save() {
        if (busy || !optionsLoaded) return;
        String name = nameField.getText();
        String priceText = priceField.getText();
        String description = descriptionField.getText();
        String imagePath = imageWasCleared ? null : selectedImagePath;
        CategoryChoice category = categoryCombo.getValue();
        PromotionChoice promotion = promotionCombo.getValue();
        if (name == null || name.isBlank()) {
            setError("Tên món ăn là bắt buộc.");
            nameField.requestFocus();
            return;
        }
        if (category == null) {
            setError("Vui lòng chọn danh mục.");
            categoryCombo.requestFocus();
            return;
        }
        BigDecimal price;
        try {
            if (priceText == null || priceText.isBlank()) throw new NumberFormatException();
            price = new BigDecimal(priceText).setScale(2, RoundingMode.UNNECESSARY);
        } catch (NumberFormatException | ArithmeticException exception) {
            setError("Giá bán bắt buộc và phải là số không âm, tối đa 2 chữ số thập phân.");
            priceField.requestFocus();
            return;
        }
        if (price.signum() < 0 || price.precision() > 12 || price.precision() - price.scale() > 10) {
            setError("Giá bán vượt giới hạn DECIMAL(12,2). Giá tối đa là 9.999.999.999,99 ₫.");
            priceField.requestFocus();
            return;
        }
        if (promotion != null && !promotion.usable() && !isCurrentPromotion(promotion)) {
            setError("Khuyến mại đã chọn không còn áp dụng được. Hãy chọn khuyến mại khác hoặc bỏ khuyến mại.");
            promotionCombo.requestFocus();
            return;
        }
        Long promotionId = promotion == null || promotion.promotion() == null ? null : promotion.promotion().id();
        boolean available = availableCheckBox.isSelected();
        long selectedCategoryId = category.category().id();
        saving = true;
        setBusy(true);
        clearMessage();
        messageLabel.setText("Đang lưu…");
        AtomicReference<String> savedImagePath = new AtomicReference<>(imagePath);
        UiTaskRunner.run(() -> {
            if (pendingImage != null) savedImagePath.set(imageStorage.store(pendingImage.toPath(), "foods"));
            if (editMode) foods.update(foodId, name, selectedCategoryId, price, description, savedImagePath.get(),
                    promotionId, available);
            else foods.create(name, selectedCategoryId, price, description, savedImagePath.get(), promotionId, available);
        }, () -> {
            if (disposed) return;
            saving = false;
            setBusy(false);
            onSaved.run();
            close();
            showNotice(editMode ? "Món ăn đã được cập nhật." : "Món ăn đã được tạo.");
        }, failure -> {
            if (disposed) return;
            saving = false;
            setBusy(false);
            if (redirectIfSessionEnded(failure)) return;
            setError(UiErrors.message(failure));
        });
    }

    private boolean isCurrentPromotion(PromotionChoice choice) {
        return editMode && originalFood != null && originalFood.promotionId() != null
                && choice.promotion() != null && choice.promotion().id() == originalFood.promotionId();
    }

    @FXML
    private void cancel() {
        if (!saving) close();
    }

    private String selectedImagePath;
    private File pendingImage;
    private boolean imageWasCleared;

    @FXML
    private void chooseImage() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Chọn ảnh món ăn");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                "Ảnh món ăn (*.png, *.jpg, *.jpeg, *.webp)", "*.png", "*.jpg", "*.jpeg", "*.webp"));
        Window owner = imagePreview.getScene() == null ? null : imagePreview.getScene().getWindow();
        File chosen = chooser.showOpenDialog(owner);
        if (chosen == null) return;
        try {
            imageStorage.validate(chosen.toPath());
            pendingImage = chosen;
            imageWasCleared = false;
            // The preview is loaded directly from the selected file; it is stored only on Save.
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
        imagePreview.setImage(imageLoader.loadFood(editMode ? foodId : 0, path, 112, 84));
        imageFileLabel.setText(path == null || path.isBlank() ? "Ảnh mặc định" : Path.of(path).getFileName().toString());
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
        if (window == null || window == closeGuardWindow) return;
        closeGuardWindow = window;
        window.addEventFilter(WindowEvent.WINDOW_CLOSE_REQUEST, event -> {
            if (saving) event.consume();
        });
        window.addEventHandler(WindowEvent.WINDOW_HIDDEN, event -> disposed = true);
    }

    private void setBusy(boolean value) {
        busy = value;
        if (saving) {
            if (!dialogRoot.getStyleClass().contains("dialog-busy")) dialogRoot.getStyleClass().add("dialog-busy");
        } else {
            dialogRoot.getStyleClass().remove("dialog-busy");
        }
        saveButton.setDisable(value || !optionsLoaded);
        cancelButton.setDisable(saving);
        nameField.setDisable(value);
        categoryCombo.setDisable(value);
        priceField.setDisable(value);
        descriptionField.setDisable(value);
        chooseImageButton.setDisable(value);
        clearImageButton.setDisable(value);
        promotionCombo.setDisable(value);
        availableCheckBox.setDisable(value);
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
        if (hasSecurityFailure(failure) && !sessions.isAuthenticated()) {
            close();
            try {
                navigator.showLogin();
            } catch (IOException exception) {
                setError(UiErrors.message(exception));
            }
            return true;
        }
        return false;
    }

    private static boolean hasSecurityFailure(Throwable failure) {
        for (Throwable current = failure; current != null; current = current.getCause()) {
            if (current instanceof SecurityException) return true;
        }
        return false;
    }

    private void showNotice(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message);
        alert.setTitle("Đã lưu");
        alert.setHeaderText(null);
        UiDialogs.style(alert, saveButton);
        alert.showAndWait();
    }

    private void close() {
        disposed = true;
        if (dialogRoot.getScene() != null && dialogRoot.getScene().getWindow() != null) {
            dialogRoot.getScene().getWindow().hide();
        }
    }

    private record FormOptions(List<Category> categories, List<Promotion> promotions,
                               List<Promotion> usablePromotions) { }

    private record CategoryChoice(Category category, String label) {
        @Override public String toString() { return label; }
    }

    private record PromotionChoice(Promotion promotion, String label, boolean usable) {
        @Override public String toString() { return label; }
    }
}
