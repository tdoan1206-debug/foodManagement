package com.foodmanagement.ui.controller;

import com.foodmanagement.model.FoodOrder;
import com.foodmanagement.model.OrderDetail;
import com.foodmanagement.model.OrderLinePricing;
import com.foodmanagement.model.OrderStatus;
import com.foodmanagement.model.OrderSummary;
import com.foodmanagement.model.PaymentMethod;
import com.foodmanagement.model.PaymentRequest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class PaymentDialogControllerTest {
    @Test
    void parsesVietnameseCashAmountsWithoutRoundingOrFloatConversion() {
        assertEquals(new BigDecimal("123.45"), PaymentDialogController.parseCashAmount("123,45").orElseThrow());
        assertEquals(0, new BigDecimal("1234567.00").compareTo(
                PaymentDialogController.parseCashAmount("1.234.567").orElseThrow()));
        assertEquals(new BigDecimal("1234567.89"),
                PaymentDialogController.parseCashAmount("1.234.567,89").orElseThrow());
        assertEquals(new BigDecimal("0"), PaymentDialogController.parseCashAmount("0").orElseThrow());

        for (String invalid : new String[]{"-1", "+1", "1.25", "1,234", "1,234.56", "1 000",
                "1,234", "1.234.567.890.123", "1000000000000", "1,2345", "1,234.5"}) {
            assertTrue(PaymentDialogController.parseCashAmount(invalid).isEmpty(), invalid);
        }
        assertTrue(PaymentDialogController.parseCashAmount("999999999999,99").isPresent());
        assertTrue(PaymentDialogController.parseCashAmount("999999999999,999").isEmpty());
        assertTrue(PaymentDialogController.parseCashAmount(null).isEmpty());
        assertTrue(PaymentDialogController.parseCashAmount(" ").isEmpty());
    }

    @Test
    void validatesExactExtraInsufficientAndZeroCash() {
        BigDecimal total = new BigDecimal("123.45");
        assertTrue(PaymentDialogController.isCashSufficient("123,45", total));
        assertTrue(PaymentDialogController.isCashSufficient("150", total));
        assertFalse(PaymentDialogController.isCashSufficient("123,44", total));
        assertFalse(PaymentDialogController.isCashSufficient("invalid", total));
        assertEquals(new BigDecimal("26.55"), PaymentDialogController.cashChange(new BigDecimal("150.00"), total));
        assertTrue(PaymentDialogController.isCashSufficient("0", BigDecimal.ZERO.setScale(2)));
        assertEquals(new BigDecimal("0.00"), PaymentDialogController.cashChange(BigDecimal.ZERO,
                BigDecimal.ZERO.setScale(2)));
        assertThrows(IllegalArgumentException.class,
                () -> PaymentDialogController.cashChange(new BigDecimal("100"), total));
    }

    @Test
    void requestCarriesTheViewedQuoteAndNeverCarriesOldCashForSimulatedTransfer() {
        OrderSummary quote = quote(new BigDecimal("123.45"));
        PaymentRequest cash = PaymentDialogController.createRequest(71, PaymentMethod.CASH, "150", quote);
        assertEquals(new BigDecimal("150"), cash.amountReceived());
        assertSame(quote, cash.confirmedSummary());

        PaymentRequest transfer = PaymentDialogController.createRequest(71,
                PaymentMethod.TRANSFER_SIMULATED, "999999", quote);
        assertNull(transfer.amountReceived());
        assertSame(quote, transfer.confirmedSummary());
        assertThrows(IllegalArgumentException.class,
                () -> PaymentDialogController.createRequest(72, PaymentMethod.CASH, "150", quote));
        assertThrows(IllegalArgumentException.class,
                () -> PaymentDialogController.createRequest(71, PaymentMethod.CASH, "123", quote));
    }

    @Test
    void addsPdfExtensionWithoutDuplicatingAnExistingExtension() {
        assertEquals(Path.of("receipt.pdf"), PaymentDialogController.withPdfExtension(Path.of("receipt")));
        assertEquals(Path.of("receipt.pdf"), PaymentDialogController.withPdfExtension(Path.of("receipt.pdf")));
        assertEquals(Path.of("receipt.PDF"), PaymentDialogController.withPdfExtension(Path.of("receipt.PDF")));
        assertThrows(NullPointerException.class, () -> PaymentDialogController.withPdfExtension(null));
    }

    private static OrderSummary quote(BigDecimal amount) {
        FoodOrder order = new FoodOrder(71, 9, 2, OrderStatus.OPEN, LocalDateTime.now(), null);
        OrderDetail detail = new OrderDetail(18, 71, 4, "Món kiểm thử", 1, amount, null);
        OrderLinePricing line = new OrderLinePricing(detail, null, amount,
                BigDecimal.ZERO.setScale(2), amount);
        return new OrderSummary(order, java.util.List.of(line), amount,
                BigDecimal.ZERO.setScale(2), amount);
    }
}
