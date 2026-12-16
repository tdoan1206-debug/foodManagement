package com.foodmanagement.service;

import com.foodmanagement.model.OrderDetail;
import com.foodmanagement.model.OrderLinePricing;
import com.foodmanagement.model.OrderPricingSnapshot;
import com.foodmanagement.model.OrderStatus;
import com.foodmanagement.model.OrderSummary;
import com.foodmanagement.model.Promotion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Pure, reusable calculation of an order's current sale estimate. */
public final class OrderPricingService {
    public OrderSummary calculate(OrderPricingSnapshot snapshot) {
        if (snapshot == null || snapshot.order() == null) {
            throw integrityFailure();
        }
        if (snapshot.order().status() == OrderStatus.OPEN && snapshot.referenceTime() == null) {
            throw integrityFailure();
        }

        List<OrderLinePricing> pricedLines = new ArrayList<>();
        BigDecimal subtotal = moneyZero();
        BigDecimal discountTotal = moneyZero();
        BigDecimal total = moneyZero();
        for (OrderPricingSnapshot.Line row : snapshot.lines()) {
            OrderDetail detail = row == null ? null : row.detail();
            if (detail == null) {
                throw new BusinessException("Dữ liệu món trong đơn không hợp lệ. Vui lòng nhờ quản trị viên kiểm tra.");
            }
            PriceEstimate estimate = estimate(detail == null ? null : detail.unitPrice(),
                    detail == null ? 0 : detail.quantity(),
                    snapshot.order().status() == OrderStatus.OPEN && row != null ? row.linkedPromotionId() : null,
                    snapshot.order().status() == OrderStatus.OPEN && row != null ? row.promotion() : null,
                    snapshot.referenceTime());
            pricedLines.add(new OrderLinePricing(detail, estimate.promotion(), estimate.grossAmount(),
                    estimate.discountAmount(), estimate.totalAmount()));
            subtotal = addWithinLimit(subtotal, estimate.grossAmount());
            discountTotal = addWithinLimit(discountTotal, estimate.discountAmount());
            total = addWithinLimit(total, estimate.totalAmount());
        }
        if (discountTotal.compareTo(subtotal) > 0
                || total.compareTo(subtotal.subtract(discountTotal)) != 0) {
            throw integrityFailure();
        }
        return new OrderSummary(snapshot.order(), pricedLines, subtotal, discountTotal, total);
    }

    /** Same line rounding, promotion, and invoice-limit rules for a read-only menu estimate. */
    public PriceEstimate estimate(BigDecimal unitPrice, int quantity, Long linkedPromotionId,
                                  Promotion promotion, LocalDateTime referenceTime) {
        if (quantity < 1 || quantity > 1000 || unitPrice == null || unitPrice.scale() > 2
                || unitPrice.signum() < 0 || unitPrice.precision() > 12) {
            throw new BusinessException("Dữ liệu món trong đơn không hợp lệ. Vui lòng nhờ quản trị viên kiểm tra.");
        }
        BigDecimal gross = unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2);
        if (gross.compareTo(OrderSummary.MAX_INVOICE_SUBTOTAL) > 0) throw moneyLimitFailure();
        Promotion appliedPromotion = null;
        BigDecimal discount = moneyZero();
        if (linkedPromotionId != null) {
            if (promotion == null || promotion.id() != linkedPromotionId || referenceTime == null) {
                throw new BusinessException(
                        "Liên kết khuyến mại của món không hợp lệ. Vui lòng nhờ quản trị viên kiểm tra.");
            }
            BigDecimal percent = PromotionRules.requireValidDiscount(promotion);
            if (promotion.isUsableAt(referenceTime)) {
                appliedPromotion = promotion;
                discount = gross.multiply(percent).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
                if (discount.compareTo(gross) > 0) throw integrityFailure();
            }
        } else if (promotion != null) {
            throw new BusinessException(
                    "Liên kết khuyến mại của món không hợp lệ. Vui lòng nhờ quản trị viên kiểm tra.");
        }
        BigDecimal total = gross.subtract(discount).setScale(2);
        return new PriceEstimate(appliedPromotion, gross, discount, total);
    }

    public record PriceEstimate(Promotion promotion, BigDecimal grossAmount,
                                BigDecimal discountAmount, BigDecimal totalAmount) { }

    private static BigDecimal addWithinLimit(BigDecimal left, BigDecimal right) {
        BigDecimal result = left.add(right).setScale(2);
        if (result.compareTo(OrderSummary.MAX_INVOICE_SUBTOTAL) > 0) throw moneyLimitFailure();
        return result;
    }

    private static BigDecimal moneyZero() {
        return BigDecimal.ZERO.setScale(2);
    }

    private static BusinessException moneyLimitFailure() {
        return new BusinessException("Tổng tiền đơn hàng vượt giới hạn lưu trữ. Vui lòng nhờ quản trị viên kiểm tra.");
    }

    private static BusinessException integrityFailure() {
        return new BusinessException("Dữ liệu tính tiền không hợp lệ. Vui lòng nhờ quản trị viên kiểm tra.");
    }
}
