package com.foodmanagement.ui;

import com.foodmanagement.service.BusinessException;

import java.sql.SQLException;

public final class UiErrors {
    private UiErrors() { }

    public static String message(Throwable failure) {
        Throwable current = failure;
        while (current != null) {
            if (current instanceof BusinessException || current instanceof SecurityException
                    || current instanceof IllegalArgumentException) return current.getMessage();
            current = current.getCause();
        }
        current = failure;
        while (current != null) {
            if (current instanceof SQLException sql) {
                String state = sql.getSQLState();
                if (state != null && state.startsWith("08")) {
                    return "Không thể kết nối cơ sở dữ liệu. Kiểm tra dịch vụ MySQL rồi thử lại.";
                }
            }
            current = current.getCause();
        }
        return "Đã xảy ra lỗi khi xử lý yêu cầu. Vui lòng thử lại.";
    }
}
