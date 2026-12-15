package com.foodmanagement.ui;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.image.Image;
import javafx.scene.layout.Region;
import javafx.stage.Modality;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.geometry.Rectangle2D;

import java.io.IOException;
import java.util.Objects;
import java.util.function.Consumer;

public final class AppNavigator {
    private final Stage stage;
    private AppControllerFactory controllerFactory;

    public AppNavigator(Stage stage) {
        this.stage = stage;
        var iconStream = getClass().getResourceAsStream("/images/foodmanagement-icon.png");
        if (iconStream != null) {
            try (iconStream) {
                stage.getIcons().add(new Image(iconStream));
            } catch (IOException exception) {
                throw new IllegalStateException("Không thể tải biểu tượng Food Management.", exception);
            }
        }
    }

    public void setControllerFactory(AppControllerFactory controllerFactory) {
        this.controllerFactory = Objects.requireNonNull(controllerFactory);
    }

    public void showLogin() throws IOException {
        stage.setTitle("Đăng nhập | Food Management");
        Parent root = load("/fxml/login.fxml");
        Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
        stage.setScene(new Scene(root,
                Math.min(1120, bounds.getWidth() * 0.92),
                Math.min(720, bounds.getHeight() * 0.90)));
        stage.setMinWidth(Math.min(800, bounds.getWidth() * 0.92));
        stage.setMinHeight(Math.min(600, bounds.getHeight() * 0.90));
        stage.centerOnScreen();
        stage.show();
    }

    public void showApplication() throws IOException {
        stage.setTitle("Food Management | Quản lý cửa hàng đồ ăn");
        Parent root = load("/fxml/main.fxml");
        Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
        double width = Math.min(1360, bounds.getWidth() * 0.94);
        double height = Math.min(780, bounds.getHeight() * 0.92);
        stage.setScene(new Scene(root, width, height));
        stage.setMinWidth(Math.min(1000, bounds.getWidth() * 0.94));
        stage.setMinHeight(Math.min(600, bounds.getHeight() * 0.92));
        stage.centerOnScreen();
        stage.show();
    }

    public Parent load(String resource) throws IOException {
        FXMLLoader loader = new FXMLLoader(getClass().getResource(resource));
        loader.setControllerFactory(controllerFactory::create);
        Parent root = loader.load();
        root.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/css/app.css")).toExternalForm());
        return root;
    }

    public <T> Parent load(String resource, Class<T> type, Consumer<T> configure) throws IOException {
        FXMLLoader loader = new FXMLLoader(getClass().getResource(resource));
        loader.setControllerFactory(controllerFactory::create);
        Parent root = loader.load();
        configure.accept(type.cast(loader.getController()));
        root.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/css/app.css")).toExternalForm());
        return root;
    }

    public <T> void openModal(String resource, String title, double width,
                              Class<T> controllerType, Consumer<T> configure) throws IOException {
        FXMLLoader loader = new FXMLLoader(getClass().getResource(resource));
        loader.setControllerFactory(controllerFactory::create);
        Parent root = loader.load();
        root.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/css/app.css")).toExternalForm());
        Stage dialog = new Stage();
        dialog.initOwner(stage);
        dialog.initModality(Modality.WINDOW_MODAL);
        dialog.setTitle(title);
        dialog.setResizable(false);
        Scene scene = new Scene(root);
        dialog.setScene(scene);
        if (root instanceof Region region) {
            region.setPrefWidth(Math.min(width, Screen.getPrimary().getVisualBounds().getWidth() * 0.90));
        }
        configure.accept(controllerType.cast(loader.getController()));
        root.applyCss();
        dialog.sizeToScene();
        dialog.setWidth(Math.min(width, Screen.getPrimary().getVisualBounds().getWidth() * 0.90));

        Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
        double maxHeight = bounds.getHeight() * 0.90;
        if (dialog.getHeight() > maxHeight) dialog.setHeight(maxHeight);
        dialog.setWidth(Math.min(dialog.getWidth(), bounds.getWidth() * 0.90));
        dialog.setOnShown(event -> {
            double x = stage.getX() + (stage.getWidth() - dialog.getWidth()) / 2;
            double y = stage.getY() + (stage.getHeight() - dialog.getHeight()) / 2;
            dialog.setX(Math.max(bounds.getMinX(), Math.min(x, bounds.getMaxX() - dialog.getWidth())));
            dialog.setY(Math.max(bounds.getMinY(), Math.min(y, bounds.getMaxY() - dialog.getHeight())));
        });
        scene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ESCAPE && !root.getStyleClass().contains("dialog-busy")) {
                dialog.close();
                event.consume();
            }
        });
        dialog.show();
    }
}
