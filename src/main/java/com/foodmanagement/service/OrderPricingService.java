package com.foodmanagement.service;

import com.foodmanagement.model.OrderDetail;
import com.foodmanagement.model.OrderLinePricing;
import com.foodmanagement.model.OrderPricingSnapshot;
import com.foodmanagement.model.OrderStatus;
import com.foodmanagement.model.OrderSummary;
import com.foodmanagement.model.Promotion;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
            validateDetail(detail);

            BigDecimal gross = detail.unitPrice().multiply(BigDecimal.valueOf(detail.quantity())).setScale(2);
            Promotion appliedPromotion = null;
            BigDecimal lineDiscount = moneyZero();
            if (snapshot.order().status() == OrderStatus.OPEN && row.linkedPromotionId() != null) {
                Promotion promotion = row.promotion();
                if (promotion == null || promotion.id() != row.linkedPromotionId()) {
                    throw new BusinessException(
                            "Liên kết khuyến mại của món không hợp lệ. Vui lòng nhờ quản trị viên kiểm tra.");
                }
                BigDecimal percent = PromotionRules.requireValidDiscount(promotion);
                if (promotion.isUsableAt(snapshot.referenceTime())) {
                    appliedPromotion = promotion;
                    lineDiscount = gross.multiply(percent)
                            .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
                    if (lineDiscount.compareTo(gross) > 0) throw integrityFailure();
                }
            } else if (snapshot.order().status() == OrderStatus.OPEN && row.promotion() != null) {
                throw new BusinessException(
                        "Liên kết khuyến mại của món không hợp lệ. Vui lòng nhờ quản trị viên kiểm tra.");
            }

            BigDecimal lineTotal = gross.subtract(lineDiscount).setScale(2);
            pricedLines.add(new OrderLinePricing(detail, appliedPromotion, gross, lineDiscount, lineTotal));
            subtotal = addWithinLimit(subtotal, gross);
            discountTotal = addWithinLimit(discountTotal, lineDiscount);
            total = addWithinLimit(total, lineTotal);
        }
        if (discountTotal.compareTo(subtotal) > 0
                || total.compareTo(subtotal.subtract(discountTotal)) != 0) {
            throw integrityFailure();
        }
        return new OrderSummary(snapshot.order(), pricedLines, subtotal, discountTotal, total);
    }

    private static void validateDetail(OrderDetail detail) {
        if (detail == null || detail.quantity() < 1 || detail.quantity() > 1000
                || detail.unitPrice() == null || detail.unitPrice().scale() > 2
                || detail.unitPrice().signum() < 0 || detail.unitPrice().precision() > 12) {
            throw new BusinessException("Dữ liệu món trong đơn không hợp lệ. Vui lòng nhờ quản trị viên kiểm tra.");
        }
        BigDecimal gross = detail.unitPrice().multiply(BigDecimal.valueOf(detail.quantity()));
        if (gross.compareTo(OrderSummary.MAX_INVOICE_SUBTOTAL) > 0) throw moneyLimitFailure();
    }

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
