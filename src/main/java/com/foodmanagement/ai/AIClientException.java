package com.foodmanagement.ai;

import java.time.Duration;
import java.util.Optional;

/** Safe failure metadata. Transport exceptions and raw server messages stay outside this boundary. */
public final class AIClientException extends Exception {
    public enum Reason {
        MISSING_API_KEY("Chưa cấu hình khóa API."),
        INVALID_CONFIG("Cấu hình dịch vụ AI không hợp lệ."),
        INVALID_REQUEST("Yêu cầu gửi tới dịch vụ AI không hợp lệ."),
        AUTHENTICATION("Không thể xác thực hoặc không đủ quyền sử dụng dịch vụ AI."),
        NOT_FOUND("Model hoặc địa chỉ dịch vụ AI không khả dụng."),
        RATE_LIMITED("Đã đạt giới hạn sử dụng dịch vụ AI."),
        SERVICE_UNAVAILABLE("Dịch vụ AI tạm thời không khả dụng."),
        HTTP_ERROR("Dịch vụ AI trả về mã HTTP ngoài dự kiến."),
        TIMEOUT("Đã hết thời gian chờ dịch vụ AI."),
        NETWORK("Không thể kết nối tới dịch vụ AI."),
        CANCELLED("Yêu cầu AI đã bị hủy."),
        EMPTY_RESPONSE("Dịch vụ AI trả về phản hồi rỗng."),
        INVALID_RESPONSE("Phản hồi AI không đúng định dạng."),
        RESPONSE_TOO_LARGE("Phản hồi AI vượt giới hạn dung lượng."),
        NO_CONTENT("Phản hồi AI bị chặn hoặc không có nội dung sử dụng được.");

        private final String message;

        Reason(String message) {
            this.message = message;
        }
    }

    private final Reason reason;
    private final Duration retryAfter;

    public AIClientException(Reason reason) {
        this(reason, null);
    }

    AIClientException(Reason reason, Duration retryAfter) {
        super(reason.message, null);
        this.reason = reason;
        this.retryAfter = retryAfter;
    }

    public Reason reason() { return reason; }
    public Optional<Duration> retryAfter() { return Optional.ofNullable(retryAfter); }
}
