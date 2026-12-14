package com.foodmanagement.service;

import com.foodmanagement.dao.AccountRepository;
import com.foodmanagement.dao.InvoiceRepository;
import com.foodmanagement.dao.InvoicePaymentException;
import com.foodmanagement.model.FoodOrder;
import com.foodmanagement.model.InvoiceDetails;
import com.foodmanagement.model.OrderPricingSnapshot;
import com.foodmanagement.model.OrderStatus;
import com.foodmanagement.model.OrderSummary;
import com.foodmanagement.model.PaymentRequest;
import com.foodmanagement.model.UserAccountDetails;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;

import java.sql.SQLException;
import java.util.Optional;

/** Session-authorized invoice quoting, simulated payment, and immutable invoice reads. */
public final class PaymentService {
    private final InvoiceRepository invoices;
    private final AccountRepository accounts;
    private final SessionManager sessions;
    private final OrderPricingService pricing;

    public PaymentService(InvoiceRepository invoices, AccountRepository accounts, SessionManager sessions) {
        this(invoices, accounts, sessions, new OrderPricingService());
    }

    public PaymentService(InvoiceRepository invoices, AccountRepository accounts, SessionManager sessions,
                          OrderPricingService pricing) {
        this.invoices = invoices;
        this.accounts = accounts;
        this.sessions = sessions;
        this.pricing = pricing;
    }

    /** Loads the amount the user must confirm before submitting a PaymentRequest. */
    public OrderSummary quoteOrder(long orderId) throws SQLException {
        requireSalesAccess();
        validateId(orderId, "Mã đơn hàng");
        OrderPricingSnapshot snapshot = invoices.findPricingSnapshotByOrderId(orderId);
        if (snapshot == null) throw new BusinessException("Không tìm thấy đơn hàng.");
        if (snapshot.order().status() != OrderStatus.OPEN) {
            throw new BusinessException("Đơn hàng không còn mở để thanh toán.");
        }
        if (snapshot.lines().isEmpty()) throw new BusinessException("Đơn hàng chưa có món để thanh toán.");
        return pricing.calculate(snapshot);
    }

    /** Settles using the authenticated session identity; the repository rechecks it in-transaction. */
    public InvoiceDetails pay(PaymentRequest request) throws SQLException {
        UserSession session = requireSalesAccess();
        if (request == null) throw new InvoicePaymentException(
                InvoicePaymentException.Reason.INVALID_PAYMENT);
        validateId(request.orderId(), "Mã đơn hàng");
        return invoices.settle(request, session.accountId(), session.role());
    }

    public Optional<InvoiceDetails> findInvoiceById(long invoiceId) throws SQLException {
        requireSalesAccess();
        validateId(invoiceId, "Mã hóa đơn");
        return invoices.findById(invoiceId);
    }

    public Optional<InvoiceDetails> findInvoiceByOrderId(long orderId) throws SQLException {
        requireSalesAccess();
        validateId(orderId, "Mã đơn hàng");
        return invoices.findByOrderId(orderId);
    }

    private UserSession requireSalesAccess() throws SQLException {
        UserSession session = sessions.requireSession();
        if (session.role() != RoleCode.ADMIN && session.role() != RoleCode.STAFF) {
            throw new SecurityException("Bạn không có quyền thực hiện nghiệp vụ bán hàng.");
        }
        UserAccountDetails current = accounts.findById(session.accountId()).orElse(null);
        if (current == null || !current.user().active()
                || !session.role().name().equals(current.role().code())) {
            sessions.end();
            throw new SecurityException("Tài khoản hoặc quyền truy cập đã thay đổi. Vui lòng đăng nhập lại.");
        }
        return session;
    }

    private static void validateId(long id, String label) {
        if (id <= 0) throw new BusinessException(label + " không hợp lệ.");
    }
}
