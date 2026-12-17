package com.foodmanagement.ui.controller;

import com.foodmanagement.ai.AIRecommendationGateway;
import com.foodmanagement.ai.AIRecommendationRequest;
import com.foodmanagement.ai.AIRecommendationResult;
import com.foodmanagement.ai.AIRecommendationResult.Failure;
import com.foodmanagement.ai.AIRecommendationResult.Status;
import com.foodmanagement.ai.AIRecommendationOption;
import com.foodmanagement.ai.AIRecommendedItem;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import com.foodmanagement.ui.AIChatConversationState;
import com.foodmanagement.ui.IconFactory;
import com.foodmanagement.ui.InvoiceHistoryPresentation;
import com.foodmanagement.service.RecommendationOrderService;
import com.foodmanagement.service.RecommendationOrderPreview;
import com.foodmanagement.model.RestaurantTable;
import com.foodmanagement.model.FoodOrder;
import com.foodmanagement.ui.UiTaskRunner;
import com.foodmanagement.ui.UiDialogs;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/** JavaFX presentation and lifecycle only; recommendation rules remain in the backend service. */
public final class AIChatController {
    private final AIRecommendationGateway recommendations;
    private final SessionManager sessions;
    private final AIChatConversationState conversation;
    private final RecommendationOrderService recommendationOrders;
    private Consumer<FoodOrder> orderAddedAction = ignored -> { };
    private final AtomicBoolean addDialogOpen = new AtomicBoolean();
    private final AtomicLong requestSequence = new AtomicLong();
    private final AtomicLong recommendationButtonSequence = new AtomicLong();
    private UserSession owner;
    private CompletableFuture<AIRecommendationResult> activeRequest;
    private Runnable sessionExpiredAction = () -> { };
    private boolean disposed;

    @FXML private VBox conversationContent;
    @FXML private VBox welcomeState;
    @FXML private ScrollPane conversationScroll;
    @FXML private TextArea messageInput;
    @FXML private Label characterCount;
    @FXML private Label requestStatus;
    @FXML private ProgressIndicator loadingIndicator;
    @FXML private Button sendButton;
    @FXML private Button stopButton;
    @FXML private Button newConversationButton;

    public AIChatController(AIRecommendationGateway recommendations, SessionManager sessions,
                            AIChatConversationState conversation) {
        this(recommendations, sessions, conversation, null);
    }

    public AIChatController(AIRecommendationGateway recommendations, SessionManager sessions,
                            AIChatConversationState conversation, RecommendationOrderService recommendationOrders) {
        this.recommendations = recommendations;
        this.sessions = sessions;
        this.conversation = conversation;
        this.recommendationOrders = recommendationOrders;
    }

    @FXML
    private void initialize() {
        owner = sessions.current().orElseThrow(() -> new SecurityException("Vui lòng đăng nhập để tiếp tục."));
        if (owner.role() != RoleCode.ADMIN && owner.role() != RoleCode.STAFF) {
            throw new SecurityException("Tài khoản không có quyền dùng trợ lý AI.");
        }
        messageInput.addEventFilter(KeyEvent.KEY_PRESSED, this::handleInputKey);
        messageInput.textProperty().addListener((observable, before, text) -> updateCharacterCount());
        newConversationButton.setGraphic(IconFactory.create(IconFactory.Name.ADD));
        sendButton.setGraphic(IconFactory.create(IconFactory.Name.SIGN_IN));
        updateCharacterCount();
        restoreConversation();
        updateRequestControls(false);
    }

    @FXML
    private void sendMessage() {
        if (disposed || activeRequest != null || recommendations.isBusy() || !sessions.isCurrent(owner)) return;
        String text = messageInput.getText() == null ? "" : messageInput.getText();
        if (text.isBlank()) {
            requestStatus.setText("Nhập câu hỏi trước khi gửi");
            messageInput.requestFocus();
            return;
        }
        if (text.codePointCount(0, text.length()) > AIRecommendationGateway.MAX_USER_CODE_POINTS) {
            requestStatus.setText("Nội dung vượt quá 500 ký tự");
            return;
        }

        final CompletableFuture<AIRecommendationResult> request;
        try {
            request = recommendations.recommend(new AIRecommendationRequest(text));
        } catch (RuntimeException failure) {
            requestStatus.setText("Không thể bắt đầu yêu cầu. Nội dung vẫn còn trong ô nhập");
            return;
        }
        if (request == null) {
            requestStatus.setText("Không thể bắt đầu yêu cầu. Nội dung vẫn còn trong ô nhập");
            return;
        }
        long identity = requestSequence.incrementAndGet();
        activeRequest = request;
        requestStatus.setText("Đang tìm món phù hợp...");
        updateRequestControls(true);
        renderPendingUser(text);

        request.whenComplete((result, failure) -> Platform.runLater(() -> {
            if (disposed || identity != requestSequence.get() || activeRequest != request) return;
            if (!sessions.isCurrent(owner)) {
                activeRequest = null;
                disposeView();
                sessionExpiredAction.run();
                return;
            }
            activeRequest = null;
            updateRequestControls(false);
            removePendingUser();
            if (failure != null) {
                requestStatus.setText("Không thể hoàn tất yêu cầu. Bạn có thể thử lại");
                messageInput.requestFocus();
                return;
            }
            if (result == null) {
                requestStatus.setText("Trợ lý AI tạm thời không khả dụng");
                return;
            }
            if (isConversationTurn(result.status())) {
                conversation.append(owner, text, result);
                messageInput.clear();
                renderTurn(text, result);
            } else {
                requestStatus.setText(messageFor(result));
                if (result.status() == Status.UNAUTHENTICATED) {
                    requestSequence.incrementAndGet();
                    disposeView();
                    sessionExpiredAction.run();
                } else {
                    messageInput.requestFocus();
                }
            }
        }));
    }

    @FXML
    private void useSuggestion(ActionEvent event) {
        if (disposed || activeRequest != null) return;
        if (event.getSource() instanceof Button button) {
            messageInput.setText(button.getText());
            messageInput.positionCaret(messageInput.getLength());
            messageInput.requestFocus();
        }
    }

    @FXML
    private void stopRequest() {
        if (activeRequest == null) return;
        CompletableFuture<AIRecommendationResult> pending = activeRequest;
        requestSequence.incrementAndGet();
        activeRequest = null;
        recommendations.cancelCurrentRequest();
        pending.cancel(true);
        removePendingUser();
        updateRequestControls(false);
        requestStatus.setText("Đã dừng yêu cầu");
        messageInput.requestFocus();
    }

    @FXML
    private void startNewConversation() {
        requestSequence.incrementAndGet();
        activeRequest = null;
        recommendations.clearConversation();
        conversation.clear();
        conversationContent.getChildren().clear();
        conversationContent.getChildren().add(welcomeState);
        welcomeState.setVisible(true);
        welcomeState.setManaged(true);
        requestStatus.setText("");
        messageInput.clear();
        updateRequestControls(false);
        messageInput.requestFocus();
    }

    private void handleInputKey(KeyEvent event) {
        if (event.getCode() == KeyCode.ENTER && !event.isShiftDown()) {
            event.consume();
            sendMessage();
        }
    }

    private void updateCharacterCount() {
        String text = messageInput.getText() == null ? "" : messageInput.getText();
        int count = text.codePointCount(0, text.length());
        characterCount.setText(count + " / 500");
        characterCount.getStyleClass().remove("status-error");
        if (count > AIRecommendationGateway.MAX_USER_CODE_POINTS) characterCount.getStyleClass().add("status-error");
        sendButton.setDisable(disposed || activeRequest != null || recommendations.isBusy()
                || count == 0 || text.isBlank() || count > AIRecommendationGateway.MAX_USER_CODE_POINTS
                || !sessions.isCurrent(owner));
    }

    private void updateRequestControls(boolean busy) {
        loadingIndicator.setVisible(busy);
        loadingIndicator.setManaged(busy);
        stopButton.setVisible(busy);
        stopButton.setManaged(busy);
        sendButton.setVisible(!busy);
        sendButton.setManaged(!busy);
        newConversationButton.setDisable(false);
        messageInput.setDisable(false);
        if (busy) sendButton.setDisable(true);
        else updateCharacterCount();
    }

    private void renderPendingUser(String text) {
        welcomeState.setVisible(false);
        welcomeState.setManaged(false);
        HBox row = new HBox();
        row.setId("pendingUserMessage");
        row.getStyleClass().add("ai-chat-user-row");
        row.getChildren().add(messageBubble(text, "ai-chat-user-bubble"));
        conversationContent.getChildren().add(row);
        scrollToLatest();
    }

    private void removePendingUser() {
        conversationContent.getChildren().removeIf(node -> "pendingUserMessage".equals(node.getId()));
    }

    private void restoreConversation() {
        List<AIChatConversationState.Turn> turns = conversation.turnsForCurrentSession();
        if (turns.isEmpty()) return;
        welcomeState.setVisible(false);
        welcomeState.setManaged(false);
        for (AIChatConversationState.Turn turn : turns) renderTurn(turn.userText(), turn.result());
    }

    private void renderTurn(String userText, AIRecommendationResult result) {
        welcomeState.setVisible(false);
        welcomeState.setManaged(false);
        HBox userRow = new HBox();
        userRow.getStyleClass().add("ai-chat-user-row");
        userRow.getChildren().add(messageBubble(userText, "ai-chat-user-bubble"));
        conversationContent.getChildren().add(userRow);

        VBox assistant = new VBox(12);
        assistant.getStyleClass().add("ai-chat-assistant-message");
        Label response = new Label(messageFor(result));
        response.setWrapText(true);
        response.setMaxWidth(Double.MAX_VALUE);
        response.getStyleClass().add("ai-chat-response-text");
        assistant.getChildren().add(response);
        if (!result.recommendations().isEmpty()) {
            Label source = new Label(result.source() == AIRecommendationResult.Source.LOCAL_FALLBACK
                    ? "Nguồn: Thực đơn hiện tại" : "Nguồn: Gemini");
            source.getStyleClass().add("ai-recommendation-source");
            assistant.getChildren().add(source);
        }
        for (AIRecommendationOption option : result.recommendations()) {
            assistant.getChildren().add(recommendationCard(option));
        }
        if (!result.recommendations().isEmpty()) {
            Label note = new Label("Giá dự kiến, có thể thay đổi khi gọi món");
            note.getStyleClass().add("ai-chat-price-note");
            assistant.getChildren().add(note);
        }
        HBox assistantRow = new HBox(assistant);
        assistantRow.getStyleClass().add("ai-chat-assistant-row");
        conversationContent.getChildren().add(assistantRow);
        requestStatus.setText("");
        scrollToLatest();
    }

    private VBox recommendationCard(AIRecommendationOption option) {
        VBox card = new VBox(12);
        card.getStyleClass().add("ai-recommendation-option");
        Label title = new Label(option.title());
        title.setWrapText(true);
        title.getStyleClass().add("ai-recommendation-title");
        card.getChildren().add(title);
        if (option.reason() != null && !option.reason().isBlank()) {
            Label reason = new Label(option.reason());
            reason.setWrapText(true);
            reason.getStyleClass().add("ai-recommendation-reason");
            card.getChildren().add(reason);
        }
        VBox rows = new VBox(8);
        rows.getStyleClass().add("ai-recommendation-items");
        for (AIRecommendedItem item : option.items()) rows.getChildren().add(recommendationItem(item));
        card.getChildren().add(rows);

        VBox totals = new VBox(6);
        totals.getStyleClass().add("ai-recommendation-totals");
        addTotal(totals, "Tạm tính", option.subtotal(), false);
        if (option.discountAmount() != null && option.discountAmount().signum() > 0) {
            addTotal(totals, "Khuyến mại", option.discountAmount().negate(), false);
        }
        addTotal(totals, "Tổng dự kiến", option.total(), true);
        card.getChildren().add(totals);
        if (recommendationOrders != null && option.items() != null && !option.items().isEmpty()) {
            Button add = new Button("Thêm vào đơn");
            add.getStyleClass().add("primary-button");
            add.setId("addRecommendationToOrder-" + recommendationButtonSequence.incrementAndGet());
            add.getStyleClass().add("ai-add-recommendation-button");
            add.setDisable(disposed || !sessions.isCurrent(owner) || addDialogOpen.get());
            add.setOnAction(event -> beginRecommendationAdd(option));
            card.getChildren().add(add);
        }
        return card;
    }

    private void beginRecommendationAdd(AIRecommendationOption option) {
        if (disposed || recommendationOrders == null || !sessions.isCurrent(owner)
                || !addDialogOpen.compareAndSet(false, true)) return;
        requestStatus.setText("Đang tải bàn và giá hiện tại…");
        UiTaskRunner.supply(() -> new OrderPreviewData(recommendationOrders.tableChoices(),
                recommendationOrders.preview(option)), data -> {
            if (disposed || !sessions.isCurrent(owner)) { addDialogOpen.set(false); return; }
            requestStatus.setText("");
            showRecommendationDialog(option, data);
        }, failure -> {
            addDialogOpen.set(false);
            if (!disposed && sessions.isCurrent(owner)) requestStatus.setText(com.foodmanagement.ui.UiErrors.message(failure));
        });
    }

    private void showRecommendationDialog(AIRecommendationOption option, OrderPreviewData data) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Thêm gợi ý vào đơn");
        dialog.setHeaderText(option.title());
        VBox body = new VBox(12);
        body.setPrefWidth(440);
        Label help = new Label("Kiểm tra giá hiện tại, chọn bàn rồi xác nhận"); help.setWrapText(true);
        VBox rows = new VBox(6);
        for (RecommendationOrderPreview.Line line : data.preview().lines()) {
            Label row = new Label(line.name() + " × " + line.quantity() + " · " + formatMoney(line.unitPrice())
                    + (line.promotionName() == null ? "" : " · " + line.promotionName())
                    + (line.discount().signum() > 0 ? " · −" + formatMoney(line.discount()) : "")
                    + " · " + formatMoney(line.lineTotal()));
            row.setWrapText(true); rows.getChildren().add(row);
        }
        Label total = new Label("Tổng hiện tại: " + formatMoney(data.preview().total()));
        Label updated = null;
        if (data.preview().lines().stream().anyMatch(RecommendationOrderPreview.Line::updatedSinceRecommendation)) {
            updated = new Label("Giá hoặc khuyến mại hiện tại đã thay đổi so với gợi ý. Hãy xác nhận theo giá đang hiển thị.");
            updated.setWrapText(true);
            updated.getStyleClass().add("warning-text");
        }
        ComboBox<RecommendationOrderService.TableChoice> selector = new ComboBox<>();
        selector.setPromptText("Chọn bàn");
        selector.getItems().setAll(data.tables());
        selector.setMaxWidth(Double.MAX_VALUE);
        selector.setCellFactory(list -> new javafx.scene.control.ListCell<>() {
            @Override protected void updateItem(RecommendationOrderService.TableChoice choice, boolean empty) {
                super.updateItem(choice, empty);
                setText(empty || choice == null ? null : choice.table().name() + " · " + tableStatus(choice.table()));
            }
        });
        selector.setButtonCell(new javafx.scene.control.ListCell<>() {
            @Override protected void updateItem(RecommendationOrderService.TableChoice choice, boolean empty) {
                super.updateItem(choice, empty);
                setText(empty || choice == null ? "Chọn bàn" : choice.table().name() + " · " + tableStatus(choice.table()));
            }
        });
        body.getChildren().add(help);
        if (updated != null) body.getChildren().add(updated);
        body.getChildren().addAll(rows, total, new Label("Bàn phục vụ"), selector);
        dialog.getDialogPane().setContent(body);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL,
                new ButtonType("Xác nhận thêm món", javafx.scene.control.ButtonBar.ButtonData.OK_DONE));
        dialog.getDialogPane().lookupButton(dialog.getDialogPane().getButtonTypes().get(1)).setDisable(true);
        selector.valueProperty().addListener((obs, old, value) ->
                dialog.getDialogPane().lookupButton(dialog.getDialogPane().getButtonTypes().get(1)).setDisable(value == null));
        Window ownerWindow = conversationContent.getScene() == null ? null : conversationContent.getScene().getWindow();
        if (ownerWindow != null) dialog.initOwner(ownerWindow);
        UiDialogs.style(dialog, conversationContent);
        dialog.setOnHidden(event -> addDialogOpen.set(false));
        ButtonType confirm = dialog.getDialogPane().getButtonTypes().get(1);
        dialog.showAndWait().ifPresent(result -> {
            if (result == confirm && selector.getValue() != null)
                confirmRecommendationAdd(selector.getValue(), data.preview(), option);
        });
    }

    private void confirmRecommendationAdd(RecommendationOrderService.TableChoice choice,
            RecommendationOrderPreview preview, AIRecommendationOption option) {
        if (disposed || !sessions.isCurrent(owner)) { requestStatus.setText("Phiên đăng nhập đã thay đổi."); return; }
        addDialogOpen.set(true);
        requestStatus.setText("Đang thêm món vào đơn…");
        UUID operation = UUID.randomUUID();
        UiTaskRunner.supply(() -> recommendationOrders.add(operation, owner, choice.table().id(),
                choice.openOrderId(), preview), result -> {
            addDialogOpen.set(false);
            if (disposed || !sessions.isCurrent(owner)) return;
            requestStatus.setText("Đã thêm gợi ý vào " + choice.table().name() + ".");
            orderAddedAction.accept(result.order());
        }, failure -> {
            addDialogOpen.set(false);
            if (disposed || !sessions.isCurrent(owner)) return;
            String message = com.foodmanagement.ui.UiErrors.message(failure);
            requestStatus.setText(message);
            if (message.contains("Giá hoặc khuyến mại đã thay đổi")) beginRecommendationAdd(option);
        });
    }

    private static String formatMoney(BigDecimal amount) {
        return String.format(java.util.Locale.forLanguageTag("vi-VN"), "%,.0f ₫", amount);
    }

    private static String tableStatus(RestaurantTable table) {
        return table.serviceStatus() == com.foodmanagement.model.RestaurantTableStatus.OCCUPIED
                ? "Đang phục vụ" : "Còn trống";
    }

    private record OrderPreviewData(List<RecommendationOrderService.TableChoice> tables,
                                    RecommendationOrderPreview preview) { }

    public void setOrderAddedAction(Consumer<FoodOrder> action) {
        orderAddedAction = action == null ? ignored -> { } : action;
    }

    private Node recommendationItem(AIRecommendedItem item) {
        VBox block = new VBox(4);
        HBox heading = new HBox(8);
        heading.getStyleClass().add("ai-recommendation-line-heading");
        Label name = new Label(item.name());
        name.setWrapText(true);
        name.getStyleClass().add("ai-recommendation-food-name");
        HBox.setHgrow(name, Priority.ALWAYS);
        Label quantity = new Label("× " + item.quantity());
        quantity.getStyleClass().add("ai-recommendation-quantity");
        heading.getChildren().addAll(name, quantity);
        block.getChildren().add(heading);

        Label price = new Label("Đơn giá " + InvoiceHistoryPresentation.money(item.unitPrice()));
        price.getStyleClass().add("ai-recommendation-price");
        block.getChildren().add(price);
        if (item.discountAmount() != null && item.discountAmount().signum() > 0) {
            Label discount = new Label("Giảm " + InvoiceHistoryPresentation.money(item.discountAmount())
                    + " · còn " + InvoiceHistoryPresentation.money(item.estimatedTotal()));
            discount.getStyleClass().add("ai-recommendation-discount");
            block.getChildren().add(discount);
        } else {
            Label lineTotal = new Label("Thành tiền " + InvoiceHistoryPresentation.money(item.estimatedTotal()));
            lineTotal.getStyleClass().add("ai-recommendation-price");
            block.getChildren().add(lineTotal);
        }
        if (item.promotionName() != null && !item.promotionName().isBlank()) {
            Label promotion = new Label(item.promotionName());
            promotion.getStyleClass().add("ai-recommendation-promotion");
            block.getChildren().add(promotion);
        }
        return block;
    }

    private static void addTotal(VBox parent, String caption, BigDecimal amount, boolean strong) {
        HBox row = new HBox(12);
        row.getStyleClass().add(strong ? "ai-recommendation-total-strong" : "ai-recommendation-total-row");
        Label name = new Label(caption);
        Label value = new Label(InvoiceHistoryPresentation.money(amount));
        value.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(value, Priority.ALWAYS);
        value.setStyle("-fx-alignment: CENTER-RIGHT;");
        row.getChildren().addAll(name, value);
        parent.getChildren().add(row);
    }

    private static Label messageBubble(String text, String styleClass) {
        Label bubble = new Label(text);
        bubble.setWrapText(true);
        bubble.setMaxWidth(560);
        bubble.getStyleClass().add(styleClass);
        return bubble;
    }

    private static String messageFor(AIRecommendationResult result) {
        if (result.source() == AIRecommendationResult.Source.LOCAL_FALLBACK) return result.message();
        if (result.status() == Status.UNAUTHENTICATED) return "Phiên đăng nhập đã hết hiệu lực. Vui lòng đăng nhập lại";
        if (result.status() == Status.NO_ELIGIBLE_ITEMS) return "Hiện chưa có món phù hợp để gợi ý";
        if (result.status() == Status.NO_MATCH) return "Không tìm thấy món phù hợp với yêu cầu này";
        if (result.status() == Status.BUSY) return "Trợ lý đang xử lý yêu cầu khác. Vui lòng chờ một chút";
        if (result.status() == Status.COOLDOWN) return "Vui lòng chờ một chút trước khi gửi yêu cầu tiếp theo";
        if (result.status() == Status.INVALID_REQUEST) return result.message();
        if (result.failure() == Failure.MISSING_API_KEY || result.failure() == Failure.INVALID_CONFIGURATION)
            return "Trợ lý AI chưa được cấu hình. Vui lòng liên hệ người quản lý";
        if (result.failure() == Failure.TIMEOUT) return "Trợ lý phản hồi quá lâu. Bạn có thể thử lại";
        if (result.failure() == Failure.RATE_LIMITED) return "Trợ lý đang giới hạn số lượt sử dụng. Vui lòng thử lại sau";
        if (result.failure() == Failure.SERVICE_UNAVAILABLE || result.failure() == Failure.NETWORK)
            return "Trợ lý AI tạm thời không khả dụng";
        if (result.status() == Status.CANCELLED) return "Yêu cầu đã được dừng";
        return result.message();
    }

    private static boolean isConversationTurn(Status status) {
        return status == Status.ANSWER || status == Status.RECOMMENDATIONS
                || status == Status.NO_MATCH || status == Status.CLARIFICATION_REQUIRED;
    }

    private void scrollToLatest() {
        Platform.runLater(() -> {
            if (!disposed) conversationScroll.setVvalue(1.0);
        });
    }

    public void disposeView() {
        if (disposed) return;
        disposed = true;
        requestSequence.incrementAndGet();
        if (activeRequest != null) {
            recommendations.cancelCurrentRequest();
            activeRequest.cancel(true);
            activeRequest = null;
        }
    }

    public void setSessionExpiredAction(Runnable action) {
        sessionExpiredAction = action == null ? () -> { } : action;
    }

}
