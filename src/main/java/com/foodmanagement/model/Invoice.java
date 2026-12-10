package com.foodmanagement.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record Invoice(long id, String invoiceNumber, long orderId, long settledBy,
                      BigDecimal subtotal, BigDecimal discountAmount, BigDecimal totalAmount,
                      BigDecimal amountReceived, BigDecimal changeAmount,
                      PaymentMethod paymentMethod, LocalDateTime paidAt) {
}
