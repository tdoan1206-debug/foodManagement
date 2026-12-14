package com.foodmanagement.dao;

import com.foodmanagement.model.PaymentMethod;
import com.foodmanagement.model.PaymentRequest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class InvoicePaymentRulesTest {
    private static final BigDecimal TOTAL = new BigDecimal("108.02");

    @Test
    void cashAcceptsExactAndExcessAmountsAndCalculatesChange() {
        InvoiceDao.PaymentAmounts exact = InvoiceDao.paymentAmounts(
                request(PaymentMethod.CASH, new BigDecimal("108.02")), TOTAL);
        InvoiceDao.PaymentAmounts excess = InvoiceDao.paymentAmounts(
                request(PaymentMethod.CASH, new BigDecimal("200.00")), TOTAL);

        assertEquals(new BigDecimal("108.02"), exact.received());
        assertEquals(new BigDecimal("0.00"), exact.change());
        assertEquals(new BigDecimal("200.00"), excess.received());
        assertEquals(new BigDecimal("91.98"), excess.change());
    }

    @Test
    void cashRejectsMissingNegativeInsufficientOverprecisionAndOverflowAmounts() {
        assertInvalid(PaymentMethod.CASH, null, TOTAL);
        assertInvalid(PaymentMethod.CASH, new BigDecimal("-0.01"), TOTAL);
        assertInvalid(PaymentMethod.CASH, new BigDecimal("108.01"), TOTAL);
        assertInvalid(PaymentMethod.CASH, new BigDecimal("108.020"), TOTAL);
        assertInvalid(PaymentMethod.CASH, new BigDecimal("1000000000000.00"), TOTAL);
    }

    @Test
    void simulatedTransferUsesBackendTotalAndRejectsAnyEnteredAmount() {
        InvoiceDao.PaymentAmounts amounts = InvoiceDao.paymentAmounts(
                request(PaymentMethod.TRANSFER_SIMULATED, null), TOTAL);

        assertEquals(TOTAL, amounts.received());
        assertEquals(new BigDecimal("0.00"), amounts.change());
        assertInvalid(PaymentMethod.TRANSFER_SIMULATED, BigDecimal.ZERO, TOTAL);
    }

    @Test
    void zeroTotalCanBeSettledWithZeroCashOrSimulatedTransfer() {
        BigDecimal zero = new BigDecimal("0.00");
        assertEquals(new BigDecimal("0.00"), InvoiceDao.paymentAmounts(
                request(PaymentMethod.CASH, zero), zero).received());
        assertEquals(new BigDecimal("0.00"), InvoiceDao.paymentAmounts(
                request(PaymentMethod.TRANSFER_SIMULATED, null), zero).received());
    }

    @Test
    void rejectsNullPaymentMethodAndInvalidBackendTotal() {
        assertInvalid(null, new BigDecimal("108.02"), TOTAL);
        assertInvalid(PaymentMethod.CASH, BigDecimal.ZERO, new BigDecimal("-0.01"));
        assertInvalid(PaymentMethod.CASH, BigDecimal.ZERO,
                new BigDecimal("1000000000000.00"));
    }

    private static PaymentRequest request(PaymentMethod method, BigDecimal received) {
        return new PaymentRequest(1, method, received, null);
    }

    private static void assertInvalid(PaymentMethod method, BigDecimal received, BigDecimal total) {
        InvoicePaymentException failure = assertThrows(InvoicePaymentException.class,
                () -> InvoiceDao.paymentAmounts(request(method, received), total));
        assertEquals(InvoicePaymentException.Reason.INVALID_PAYMENT, failure.reason());
    }
}
