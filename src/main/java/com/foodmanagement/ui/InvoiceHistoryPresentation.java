package com.foodmanagement.ui;

import com.foodmanagement.model.PaymentMethod;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Pos;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.Tooltip;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.Function;

/** Display formatting shared by the history list and invoice detail. */
public final class InvoiceHistoryPresentation {
    private static final Locale VI = Locale.forLanguageTag("vi-VN");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm", VI);

    private InvoiceHistoryPresentation() { }

    public static String money(BigDecimal value) {
        DecimalFormat format = new DecimalFormat("#,##0.##' ₫'", DecimalFormatSymbols.getInstance(VI));
        format.setRoundingMode(RoundingMode.UNNECESSARY);
        return format.format(value);
    }

    public static String date(LocalDateTime value) {
        return value == null ? "—" : DATE.format(value);
    }

    public static String method(PaymentMethod method) {
        return method == PaymentMethod.CASH ? "Tiền mặt" : "Chuyển khoản";
    }

    public static <T> TableColumn<T, String> column(String title, double minWidth, double width,
                                                    Function<T, String> value, boolean rightAligned) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setMinWidth(minWidth);
        column.setPrefWidth(width);
        column.setSortable(false);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue())));
        column.setCellFactory(ignored -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : item);
                setTooltip(empty || item == null || item.isBlank() ? null : new Tooltip(item));
                setAlignment(rightAligned ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
            }
        });
        return column;
    }
}
