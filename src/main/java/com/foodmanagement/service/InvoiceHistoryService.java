package com.foodmanagement.service;

import com.foodmanagement.dao.AccountRepository;
import com.foodmanagement.dao.InvoiceRepository;
import com.foodmanagement.model.InvoiceHistoryDetails;
import com.foodmanagement.model.InvoiceHistoryFilter;
import com.foodmanagement.model.InvoiceHistoryPage;
import com.foodmanagement.model.InvoiceHistoryQuery;
import com.foodmanagement.model.PaymentMethod;
import com.foodmanagement.security.SessionManager;

import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/** Read-only, authorized access to paid invoices and their PDF receipts. */
public final class InvoiceHistoryService {
    public static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final LocalDate MIN_DATE = LocalDate.of(1000, 1, 1);
    private static final LocalDate MAX_END_DATE = LocalDate.of(9999, 12, 30);
    private final InvoiceRepository invoices;
    private final AccountRepository accounts;
    private final SessionManager sessions;
    private final InvoicePdfService pdfs;

    public InvoiceHistoryService(InvoiceRepository invoices, AccountRepository accounts, SessionManager sessions) {
        this(invoices, accounts, sessions, new InvoicePdfService());
    }

    public InvoiceHistoryService(InvoiceRepository invoices, AccountRepository accounts, SessionManager sessions,
                                 InvoicePdfService pdfs) {
        this.invoices = Objects.requireNonNull(invoices);
        this.accounts = Objects.requireNonNull(accounts);
        this.sessions = Objects.requireNonNull(sessions);
        this.pdfs = Objects.requireNonNull(pdfs);
    }

    public InvoiceHistoryPage search(InvoiceHistoryFilter filter) throws SQLException {
        SalesAccess.require(accounts, sessions);
        return invoices.searchPaidHistory(validate(filter));
    }

    public Optional<InvoiceHistoryDetails> findById(long invoiceId) throws SQLException {
        SalesAccess.require(accounts, sessions);
        if (invoiceId <= 0) throw new BusinessException("Mã hóa đơn không hợp lệ.");
        return invoices.findPaidHistoryById(invoiceId);
    }

    /** Reuses the Day 7 renderer after a fresh authorized history read. */
    public Path exportPdf(long invoiceId, Path destination) throws SQLException, InvoicePdfException {
        InvoiceHistoryDetails history = findById(invoiceId)
                .orElseThrow(() -> new BusinessException("Không tìm thấy hóa đơn đã thanh toán."));
        return pdfs.write(history.details(), destination);
    }

    static InvoiceHistoryQuery validate(InvoiceHistoryFilter filter) {
        if (filter == null) throw new BusinessException("Bộ lọc hóa đơn không hợp lệ.");
        String number = filter.invoiceNumber();
        if (number != null) {
            if (number.codePoints().anyMatch(Character::isISOControl)) {
                throw new BusinessException("Mã hóa đơn tìm kiếm không hợp lệ.");
            }
            number = number.strip();
            if (number.isEmpty()) number = null;
            else if (number.codePointCount(0, number.length()) > 30) {
                throw new BusinessException("Mã hóa đơn tìm kiếm tối đa 30 ký tự.");
            }
        }
        LocalDate start = filter.startDate();
        LocalDate end = filter.endDate();
        if ((start != null && (start.isBefore(MIN_DATE) || start.isAfter(MAX_END_DATE.plusDays(1))))
                || (end != null && (end.isBefore(MIN_DATE) || end.isAfter(MAX_END_DATE)))
                || (start != null && end != null && start.isAfter(end))) {
            throw new BusinessException("Khoảng ngày không hợp lệ.");
        }
        PaymentMethod method = null;
        if (filter.paymentMethod() != null && !filter.paymentMethod().isBlank()) {
            try {
                method = PaymentMethod.valueOf(filter.paymentMethod().strip().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException invalid) {
                throw new BusinessException("Phương thức thanh toán không hợp lệ.");
            }
        }
        if (filter.pageIndex() < 0 || filter.pageSize() < 1
                || filter.pageSize() > InvoiceHistoryFilter.MAX_PAGE_SIZE) {
            throw new BusinessException("Thông tin phân trang không hợp lệ.");
        }
        // MySQL DATETIME stores the local wall time in BUSINESS_ZONE.
        return new InvoiceHistoryQuery(number, start == null ? null : start.atStartOfDay(),
                end == null ? null : end.plusDays(1).atStartOfDay(), method,
                filter.pageIndex(), filter.pageSize());
    }
}
