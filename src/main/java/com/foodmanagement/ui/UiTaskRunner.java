package com.foodmanagement.ui;

import javafx.application.Platform;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** Keeps JDBC work off the JavaFX application thread. */
public final class UiTaskRunner {
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "foodmanagement-db");
        thread.setDaemon(true);
        return thread;
    });

    private UiTaskRunner() { }

    public static <T> void supply(Callable<T> operation, Consumer<T> onSuccess, Consumer<Throwable> onFailure) {
        EXECUTOR.submit(() -> {
            try {
                T result = operation.call();
                Platform.runLater(() -> onSuccess.accept(result));
            } catch (Exception exception) {
                Platform.runLater(() -> onFailure.accept(exception));
            }
        });
    }

    public static void run(CheckedRunnable operation, Runnable onSuccess, Consumer<Throwable> onFailure) {
        EXECUTOR.submit(() -> {
            try {
                operation.run();
                Platform.runLater(onSuccess);
            } catch (Exception exception) {
                Platform.runLater(() -> onFailure.accept(exception));
            }
        });
    }

    @FunctionalInterface
    public interface CheckedRunnable { void run() throws Exception; }
}
