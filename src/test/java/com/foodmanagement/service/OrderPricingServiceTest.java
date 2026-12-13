package com.foodmanagement.service;

import com.foodmanagement.model.FoodOrder;
import com.foodmanagement.model.OrderDetail;
import com.foodmanagement.model.OrderPricingSnapshot;
import com.foodmanagement.model.OrderStatus;
import com.foodmanagement.model.OrderSummary;
import com.foodmanagement.model.Promotion;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OrderPricingServiceTest {
    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 10, 10, 0);
    private final OrderPricingService pricing = new OrderPricingService();

    @Test
    void promotionStartIsInclusiveAndEndIsExclusive() {
        Promotion promotion = promotion(new BigDecimal("10.00"), START, START.plusHours(1), true);
        OrderPricingSnapshot atStart = snapshot(OrderStatus.OPEN, START,
                line(1, 100, promotion.id(), promotion));
        OrderPricingSnapshot atEnd = snapshot(OrderStatus.OPEN, START.plusHours(1),
                line(1, 100, promotion.id(), promotion));

        assertEquals(new BigDecimal("10.00"), pricing.calculate(atStart).discountAmount());
        assertEquals(new BigDecimal("0.00"), pricing.calculate(atEnd).discountAmount());
    }

    @Test
    void roundsEachLineHalfUpBeforeAddingDiscounts() {
        Promotion promotion = promotion(new BigDecimal("10.00"), START.minusDays(1), START.plusDays(1), true);
        OrderSummary summary = pricing.calculate(snapshot(OrderStatus.OPEN, START,
                line(1, new BigDecimal("0.05"), promotion.id(), promotion),
                line(2, new BigDecimal("0.05"), promotion.id(), promotion)));

        assertEquals(new BigDecimal("0.10"), summary.subtotal());
        assertEquals(new BigDecimal("0.02"), summary.discountAmount());
        assertEquals(new BigDecimal("0.08"), summary.totalAmount());
        assertEquals(new BigDecimal("0.01"), summary.lines().getFirst().discountAmount());
    }

    @Test
    void disabledOrExpiredPromotionDoesNotDiscountAndClosedOrdersStayHistorical() {
        Promotion inactive = promotion(new BigDecimal("25.00"), START.minusDays(2), START.minusDays(1), false);
        OrderSummary open = pricing.calculate(snapshot(OrderStatus.OPEN, START,
                line(1, new BigDecimal("80.00"), inactive.id(), inactive)));
        OrderSummary paid = pricing.calculate(snapshot(OrderStatus.PAID, START,
                line(1, new BigDecimal("80.00"), inactive.id(), inactive)));

        assertEquals(new BigDecimal("0.00"), open.discountAmount());
        assertNull(open.lines().getFirst().promotion());
        assertEquals(new BigDecimal("0.00"), paid.discountAmount());
        assertEquals(new BigDecimal("80.00"), paid.totalAmount());
        assertNull(paid.lines().getFirst().promotion());
    }

    @Test
    void rejectsBrokenLinkedPromotionAndInvalidPercentageData() {
        assertThrows(BusinessException.class, () -> pricing.calculate(snapshot(OrderStatus.OPEN, START,
                line(1, 100, 5L, null))));

        Promotion invalidPercent = promotion(new BigDecimal("100.01"), START.minusDays(1), START.plusDays(1), true);
        assertThrows(BusinessException.class, () -> pricing.calculate(snapshot(OrderStatus.OPEN, START,
                line(1, 100, invalidPercent.id(), invalidPercent))));

        assertThrows(BusinessException.class, () -> pricing.calculate(snapshot(OrderStatus.OPEN, null,
                line(1, 100, null, null))));
    }

    @Test
    void acceptsMaximumTotalAndRejectsOverflow() {
        OrderSummary atLimit = pricing.calculate(snapshot(OrderStatus.OPEN, START,
                line(1, new BigDecimal("9999999999.99"), null, null, 100),
                line(2, new BigDecimal("0.99"), null, null)));
        assertEquals(OrderSummary.MAX_INVOICE_SUBTOTAL, atLimit.totalAmount());

        assertThrows(BusinessException.class, () -> pricing.calculate(snapshot(OrderStatus.OPEN, START,
                line(1, new BigDecimal("9999999999.99"), null, null, 100),
                line(2, new BigDecimal("1.00"), null, null))));
    }

    @Test
    void emptyOrderHasScaledZeroAmounts() {
        OrderSummary summary = pricing.calculate(snapshot(OrderStatus.OPEN, START));
        assertEquals(new BigDecimal("0.00"), summary.subtotal());
        assertEquals(new BigDecimal("0.00"), summary.discountAmount());
        assertEquals(new BigDecimal("0.00"), summary.totalAmount());
    }

    private static OrderPricingSnapshot snapshot(OrderStatus status, LocalDateTime at,
                                                   OrderPricingSnapshot.Line... lines) {
        FoodOrder order = new FoodOrder(21, 4, 1, status, START.minusMinutes(1), null);
        return new OrderPricingSnapshot(order, List.of(lines), at);
    }

    private static OrderPricingSnapshot.Line line(long id, long price, Long promotionId, Promotion promotion) {
        return line(id, BigDecimal.valueOf(price), promotionId, promotion);
    }

    private static OrderPricingSnapshot.Line line(long id, BigDecimal price, Long promotionId, Promotion promotion) {
        return line(id, price, promotionId, promotion, 1);
    }

    private static OrderPricingSnapshot.Line line(long id, BigDecimal price, Long promotionId,
                                                   Promotion promotion, int quantity) {
        OrderDetail detail = new OrderDetail(id, 21, 50 + id, "Món " + id, quantity, price, null);
        return new OrderPricingSnapshot.Line(detail, promotionId, promotion);
    }

    private static Promotion promotion(BigDecimal percent, LocalDateTime startsAt,
                                       LocalDateTime endsAt, boolean active) {
        return new Promotion(7, "Giảm giá", percent, startsAt, endsAt, active);
    }
}
