package com.foodmanagement.service;

import com.foodmanagement.dao.AccountRepository;
import com.foodmanagement.dao.InvoiceRepository;
import com.foodmanagement.model.FoodOrder;
import com.foodmanagement.model.Invoice;
import com.foodmanagement.model.InvoiceDetails;
import com.foodmanagement.model.OrderDetail;
import com.foodmanagement.model.OrderPricingSnapshot;
import com.foodmanagement.model.OrderStatus;
import com.foodmanagement.model.OrderSummary;
import com.foodmanagement.model.PaymentMethod;
import com.foodmanagement.model.PaymentRequest;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class PaymentServiceTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 14, 10, 0);

    @Test
    void derivesSettlerFromAuthenticatedAdminOrStaffSession() throws Exception {
        for (RoleCode role : List.of(RoleCode.ADMIN, RoleCode.STAFF)) {
            AuthenticationServiceTest.MemoryAccounts accounts = accounts();
            SessionManager sessions = session(role);
            FakeInvoices invoices = new FakeInvoices();
            PaymentService service = new PaymentService(invoices, accounts, sessions);
            OrderSummary quote = service.quoteOrder(5);

            service.pay(new PaymentRequest(5, PaymentMethod.CASH, quote.totalAmount(), quote));

            assertEquals(role == RoleCode.ADMIN ? 1 : 2, invoices.settledBy);
            assertEquals(role, invoices.sessionRole);
        }
    }

    @Test
    void rejectsMissingSessionAndInvalidatesInactiveOrChangedAccounts() throws Exception {
        var accounts = accounts();
        PaymentService anonymous = new PaymentService(new FakeInvoices(), accounts, new SessionManager());
        assertThrows(SecurityException.class, () -> anonymous.quoteOrder(5));

        SessionManager inactiveSession = new SessionManager();
        inactiveSession.start(new UserSession(3, "locked", "Locked", RoleCode.STAFF));
        PaymentService inactive = new PaymentService(new FakeInvoices(), accounts, inactiveSession);
        assertThrows(SecurityException.class, () -> inactive.quoteOrder(5));
        assertTrue(inactiveSession.current().isEmpty());

        SessionManager changedRole = session(RoleCode.STAFF);
        accounts.add(2, 1, "nhanvien", "Staff@123", "Nhân viên", true);
        PaymentService stale = new PaymentService(new FakeInvoices(), accounts, changedRole);
        assertThrows(SecurityException.class, () -> stale.quoteOrder(5));
        assertTrue(changedRole.current().isEmpty());
    }

    @Test
    void rejectsInvalidOrderAndDoesNotQuoteClosedOrEmptyOrder() throws Exception {
        var accounts = accounts();
        SessionManager sessions = session(RoleCode.ADMIN);
        FakeInvoices invoices = new FakeInvoices();
        PaymentService service = new PaymentService(invoices, accounts, sessions);

        assertThrows(BusinessException.class, () -> service.quoteOrder(0));
        invoices.snapshot = new OrderPricingSnapshot(new FoodOrder(5, 9, 1, OrderStatus.PAID, NOW, NOW),
                List.of(), NOW);
        assertThrows(BusinessException.class, () -> service.quoteOrder(5));
        invoices.snapshot = new OrderPricingSnapshot(new FoodOrder(5, 9, 1, OrderStatus.OPEN, NOW, null),
                List.of(), NOW);
        assertThrows(BusinessException.class, () -> service.quoteOrder(5));
    }

    private static AuthenticationServiceTest.MemoryAccounts accounts() {
        return new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
    }

    private static SessionManager session(RoleCode role) {
        SessionManager sessions = new SessionManager();
        sessions.start(role == RoleCode.ADMIN
                ? new UserSession(1, "admin", "Admin", role)
                : new UserSession(2, "staff", "Staff", role));
        return sessions;
    }

    private static OrderPricingSnapshot defaultSnapshot() {
        FoodOrder order = new FoodOrder(5, 9, 1, OrderStatus.OPEN, NOW.minusMinutes(1), null);
        OrderDetail line = new OrderDetail(7, 5, 3, "Món snapshot", 2, new BigDecimal("10.00"), null);
        return new OrderPricingSnapshot(order, List.of(new OrderPricingSnapshot.Line(line, null, null)), NOW);
    }

    private static final class FakeInvoices implements InvoiceRepository {
        @Override public com.foodmanagement.model.InvoiceHistoryPage searchPaidHistory(
                com.foodmanagement.model.InvoiceHistoryQuery query) { throw new UnsupportedOperationException(); }
        @Override public Optional<com.foodmanagement.model.InvoiceHistoryDetails> findPaidHistoryById(long id) {
            throw new UnsupportedOperationException();
        }
        private OrderPricingSnapshot snapshot = defaultSnapshot();
        private long settledBy;
        private RoleCode sessionRole;

        @Override public OrderPricingSnapshot findPricingSnapshotByOrderId(long orderId) {
            return snapshot.order().id() == orderId ? snapshot : null;
        }

        @Override public InvoiceDetails settle(PaymentRequest request, long actor, RoleCode role) {
            settledBy = actor;
            sessionRole = role;
            return new InvoiceDetails(new Invoice(1, "INV-" + request.orderId(), request.orderId(), actor,
                    new BigDecimal("20.00"), BigDecimal.ZERO.setScale(2), new BigDecimal("20.00"),
                    new BigDecimal("20.00"), BigDecimal.ZERO.setScale(2), request.paymentMethod(), NOW),
                    List.of(snapshot.lines().getFirst().detail()));
        }

        @Override public Optional<InvoiceDetails> findById(long invoiceId) { return Optional.empty(); }
        @Override public Optional<InvoiceDetails> findByOrderId(long orderId) { return Optional.empty(); }
    }
}
