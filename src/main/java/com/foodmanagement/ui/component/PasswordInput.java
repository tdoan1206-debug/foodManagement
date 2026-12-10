package com.foodmanagement.ui.component;

import com.foodmanagement.ui.IconFactory;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.AccessibleRole;
import javafx.scene.control.Button;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.StackPane;

/** Password field with an inline reveal control that preserves text and caret position. */
public final class PasswordInput extends StackPane {
    private final PasswordField masked = new PasswordField();
    private final TextField visible = new TextField();
    private final Button reveal = new Button();
    private EventHandler<ActionEvent> action;

    public PasswordInput() {
        getStyleClass().add("password-input");
        setAccessibleRole(AccessibleRole.TEXT_FIELD);
        masked.getStyleClass().add("text-input");
        visible.getStyleClass().add("text-input");
        masked.setMaxWidth(Double.MAX_VALUE);
        visible.setMaxWidth(Double.MAX_VALUE);
        masked.textProperty().bindBidirectional(visible.textProperty());
        visible.setManaged(false);
        visible.setVisible(false);
        masked.setOnAction(event -> fireAction());
        visible.setOnAction(event -> fireAction());

        reveal.getStyleClass().add("password-reveal");
        reveal.setAccessibleRole(AccessibleRole.BUTTON);
        reveal.setAccessibleText("Hiện mật khẩu");
        reveal.setTooltip(new Tooltip("Hiện mật khẩu"));
        reveal.setGraphic(IconFactory.create(IconFactory.Name.EYE));
        reveal.setOnAction(event -> toggleVisibility());
        StackPane.setAlignment(reveal, Pos.CENTER_RIGHT);
        StackPane.setMargin(reveal, new Insets(0, 4, 0, 0));

        getChildren().addAll(masked, visible, reveal);
        setPrefHeight(38);
        setMinHeight(38);
        setMaxHeight(38);
        addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ENTER && action != null) {
                fireAction();
                event.consume();
            }
        });
    }

    public String getText() { return masked.getText(); }
    public void clear() { masked.clear(); }
    public void requestInputFocus() { activeField().requestFocus(); }
    public String getPromptText() { return masked.getPromptText(); }
    public void setPromptText(String text) { masked.setPromptText(text); visible.setPromptText(text); }
    public String getFieldAccessibleText() { return masked.getAccessibleText(); }
    public void setFieldAccessibleText(String text) {
        setAccessibleText(text);
        masked.setAccessibleText(text);
        visible.setAccessibleText(text);
    }
    public void setOnAction(EventHandler<ActionEvent> action) { this.action = action; }

    private TextField activeField() { return visible.isVisible() ? visible : masked; }

    private void toggleVisibility() {
        TextField current = activeField();
        int caret = current.getCaretPosition();
        boolean show = !visible.isVisible();
        visible.setManaged(show);
        visible.setVisible(show);
        masked.setManaged(!show);
        masked.setVisible(!show);
        TextField target = activeField();
        target.positionCaret(Math.min(caret, target.getLength()));
        target.requestFocus();
        reveal.setGraphic(IconFactory.create(show ? IconFactory.Name.EYE_OFF : IconFactory.Name.EYE));
        reveal.setAccessibleText(show ? "Ẩn mật khẩu" : "Hiện mật khẩu");
        reveal.setTooltip(new Tooltip(show ? "Ẩn mật khẩu" : "Hiện mật khẩu"));
    }

    private void fireAction() {
        if (action != null) action.handle(new ActionEvent(this, null));
    }
}
