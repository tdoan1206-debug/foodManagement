package com.foodmanagement;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/** Entry point for the JavaFX desktop application. */
public final class Main extends Application {
    @Override
    public void start(Stage stage) {
        Label message = new Label("Khởi tạo Food Management thành công — JavaFX sẵn sàng.");
        message.setStyle("-fx-font-size: 18px; -fx-text-fill: #263238;");
        StackPane root = new StackPane(message);
        root.setStyle("-fx-background-color: #f5f7fa; -fx-padding: 32px;");
        stage.setTitle("Food Management | Quản lý cửa hàng đồ ăn");
        stage.setMinWidth(640);
        stage.setMinHeight(400);
        stage.setScene(new Scene(root, 900, 600));
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
