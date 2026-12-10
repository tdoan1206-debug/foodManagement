package com.foodmanagement.ui;

import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;

import java.util.Objects;

/** Shared ownership and styling for application alerts. */
public final class UiDialogs {
    private UiDialogs() { }

    public static void style(Dialog<?> dialog, Node ownerNode) {
        if (ownerNode != null && ownerNode.getScene() != null && ownerNode.getScene().getWindow() != null
                && dialog.getOwner() == null) {
            dialog.initOwner(ownerNode.getScene().getWindow());
        }
        String stylesheet = Objects.requireNonNull(
                UiDialogs.class.getResource("/css/app.css")).toExternalForm();
        if (!dialog.getDialogPane().getStylesheets().contains(stylesheet)) {
            dialog.getDialogPane().getStylesheets().add(stylesheet);
        }
        if (dialog instanceof Alert alert) {
            switch (alert.getAlertType()) {
                case CONFIRMATION -> alert.getDialogPane().setGraphic(IconFactory.create(IconFactory.Name.WARNING));
                case ERROR -> alert.getDialogPane().setGraphic(IconFactory.create(IconFactory.Name.ERROR));
                default -> alert.getDialogPane().setGraphic(IconFactory.create(IconFactory.Name.CHECK));
            }
            Node accept = alert.getDialogPane().lookupButton(ButtonType.OK);
            if (accept != null) accept.getStyleClass().add("primary-button");
            Node cancel = alert.getDialogPane().lookupButton(ButtonType.CANCEL);
            if (cancel != null) cancel.getStyleClass().add("secondary-button");
        }
    }
}
