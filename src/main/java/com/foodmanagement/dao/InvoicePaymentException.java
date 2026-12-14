package com.foodmanagement.dao;

/** A payment attempt rejected after its transaction observed current database state. */
public final class InvoicePaymentException extends RuntimeException {
    public enum Reason {
        ACTOR_NOT_FOUND,
        ACTOR_INACTIVE,
        ACTOR_ROLE_CHANGED,
        ORDER_NOT_FOUND,
        TABLE_NOT_FOUND,
        TABLE_INACTIVE,
        ORDER_TABLE_MISMATCH,
        ORDER_NOT_OPEN,
        OPEN_ORDER_MISMATCH,
        INVOICE_EXISTS,
        EMPTY_ORDER,
        QUOTE_CHANGED,
        INVALID_PAYMENT,
        ORDER_UPDATE_CONFLICT,
        CONCURRENT_UPDATE
    }

    private final Reason reason;

    public InvoicePaymentException(Reason reason) {
        super(messageFor(reason));
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }

    private static String messageFor(Reason reason) {
        return switch (reason) {
            case ACTOR_NOT_FOUND -> "Không tìm thấy tài khoản thực hiện thanh toán.";
            case ACTOR_INACTIVE -> "Tài khoản đã bị khóa. Vui lòng đăng nhập lại bằng tài khoản còn hoạt động.";
            case ACTOR_ROLE_CHANGED -> "Vai trò tài khoản đã thay đổi. Vui lòng đăng nhập lại.";
            case ORDER_NOT_FOUND -> "Không tìm thấy đơn hàng.";
            case TABLE_NOT_FOUND -> "Không tìm thấy bàn của đơn hàng.";
            case TABLE_INACTIVE -> "Bàn đã ngừng hoạt động, không thể thanh toán đơn này.";
            case ORDER_TABLE_MISMATCH -> "Dữ liệu bàn và đơn hàng không nhất quán. Vui lòng tải lại.";
            case ORDER_NOT_OPEN -> "Đơn hàng không còn mở để thanh toán.";
            case OPEN_ORDER_MISMATCH -> "Bàn có dữ liệu đơn đang mở không nhất quán. Vui lòng nhờ quản trị viên kiểm tra.";
            case INVOICE_EXISTS -> "Đơn hàng đã có hóa đơn, không thể thanh toán lần nữa.";
            case EMPTY_ORDER -> "Đơn hàng chưa có món để thanh toán.";
            case QUOTE_CHANGED -> "Nội dung đơn hoặc giá/khuyến mại đã thay đổi. Vui lòng tải lại và xác nhận số tiền mới.";
            case INVALID_PAYMENT -> "Thông tin thanh toán không hợp lệ. Vui lòng kiểm tra phương thức và số tiền.";
            case ORDER_UPDATE_CONFLICT -> "Đơn hàng vừa được cập nhật đồng thời. Vui lòng tải lại trạng thái thanh toán.";
            case CONCURRENT_UPDATE -> "Đơn hàng đang được xử lý ở nơi khác. Vui lòng tải lại rồi thử lại.";
        };
    }
}
