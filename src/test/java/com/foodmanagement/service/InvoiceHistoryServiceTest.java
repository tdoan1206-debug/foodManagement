package com.foodmanagement.service;

import com.foodmanagement.dao.InvoiceRepository;
import com.foodmanagement.model.*;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class InvoiceHistoryServiceTest {
    private final AuthenticationServiceTest.MemoryAccounts accounts =
            new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
    private final SessionManager sessions = new SessionManager();
    private final HistoryRepository repository = new HistoryRepository();
    private final InvoiceHistoryService service = new InvoiceHistoryService(repository, accounts, sessions);

    @Test
    void adminAndStaffCanSearchAllAndReadOtherCashiersInvoices() throws Exception {
        for (RoleCode role : RoleCode.values()) {
            sessions.start(new UserSession(role == RoleCode.ADMIN ? 1 : 2, "user", "User", role));
            var filter = new InvoiceHistoryFilter("  INV_%!  ", LocalDate.of(2026, 12, 1),
                    LocalDate.of(2026, 12, 15), " cash ", 2, 10);
            var page = service.search(filter);
            assertEquals(0, page.totalCount());
            assertEquals("INV_%!", repository.query.invoiceNumber());
            assertEquals(LocalDate.of(2026, 12, 1).atStartOfDay(), repository.query.fromInclusive());
            assertEquals(LocalDate.of(2026, 12, 16).atStartOfDay(), repository.query.toExclusive());
            assertEquals(PaymentMethod.CASH, repository.query.paymentMethod());
            assertEquals(2, repository.query.pageIndex());
            assertEquals(10, repository.query.pageSize());
            assertTrue(service.findById(42).isEmpty());
            assertEquals(42, repository.lastId);
            sessions.end();
        }
    }

    @Test
    void rejectsAnonymousInactiveAndChangedRoleBeforeRepositoryAccess() throws Exception {
        assertThrows(SecurityException.class, () -> service.search(InvoiceHistoryFilter.defaults()));
        assertThrows(SecurityException.class, () -> service.findById(1));
        assertThrows(SecurityException.class, () -> service.exportPdf(1, Path.of("unused.pdf")));
        sessions.start(new UserSession(3, "locked", "Locked", RoleCode.STAFF));
        assertThrows(SecurityException.class, () -> service.findById(1));
        assertTrue(sessions.current().isEmpty());
        sessions.start(new UserSession(2, "staff", "Staff", RoleCode.ADMIN));
        assertThrows(SecurityException.class, () -> service.search(InvoiceHistoryFilter.defaults()));
        assertTrue(sessions.current().isEmpty());
        assertNull(repository.query);
        assertEquals(0, repository.lastId);
    }

    @Test
    void validatesFiltersAndIdsBeforeCallingRepository() throws Exception {
        sessions.start(new UserSession(2, "staff", "Staff", RoleCode.STAFF));
        LocalDate day = LocalDate.of(2026, 12, 15);
        for (InvoiceHistoryFilter invalid : new InvoiceHistoryFilter[]{
                null, new InvoiceHistoryFilter("x".repeat(31), null, null, null, 0, 20),
                new InvoiceHistoryFilter("a\nb", null, null, null, 0, 20),
                new InvoiceHistoryFilter(null, day, day.minusDays(1), null, 0, 20),
                new InvoiceHistoryFilter(null, null, LocalDate.MAX, null, 0, 20),
                new InvoiceHistoryFilter(null, null, null, "BANK", 0, 20),
                new InvoiceHistoryFilter(null, null, null, null, -1, 20),
                new InvoiceHistoryFilter(null, null, null, null, 0, 0),
                new InvoiceHistoryFilter(null, null, null, null, 0, 101)}) {
            assertThrows(BusinessException.class, () -> service.search(invalid));
        }
        assertThrows(BusinessException.class, () -> service.findById(0));
        assertThrows(BusinessException.class, () -> service.exportPdf(42, Path.of("unused.pdf")));
        assertNull(repository.query);
        service.search(new InvoiceHistoryFilter("  ", null, null, " ", 0, 100));
        assertNull(repository.query.invoiceNumber());
        assertNull(repository.query.paymentMethod());
        assertNull(repository.query.fromInclusive());
        assertNull(repository.query.toExclusive());
    }

    private static final class HistoryRepository implements InvoiceRepository {
        InvoiceHistoryQuery query;
        long lastId;
        @Override public InvoiceHistoryPage searchPaidHistory(InvoiceHistoryQuery query) {
            this.query = query;
            return new InvoiceHistoryPage(java.util.List.of(), 0, query.pageIndex(), query.pageSize());
        }
        @Override public Optional<InvoiceHistoryDetails> findPaidHistoryById(long id) {
            lastId = id;
            return Optional.empty();
        }
        @Override public OrderPricingSnapshot findPricingSnapshotByOrderId(long id) { throw new UnsupportedOperationException(); }
        @Override public InvoiceDetails settle(PaymentRequest request, long actor, RoleCode role) { throw new UnsupportedOperationException(); }
        @Override public Optional<InvoiceDetails> findById(long id) { throw new UnsupportedOperationException(); }
        @Override public Optional<InvoiceDetails> findByOrderId(long id) { throw new UnsupportedOperationException(); }
    }
}
