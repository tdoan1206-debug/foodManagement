package com.foodmanagement.service;

import com.foodmanagement.dao.OrderOpenResult;
import com.foodmanagement.dao.OrderItemAddResult;
import com.foodmanagement.dao.OrderDetailMutationResult;
import com.foodmanagement.dao.OrderRepository;
import com.foodmanagement.model.FoodOrder;
import com.foodmanagement.model.OrderDetail;
import com.foodmanagement.model.OrderPricingSnapshot;
import com.foodmanagement.model.OrderStatus;
import com.foodmanagement.model.OrderSummary;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class OrderServiceTest {
    private static final LocalDateTime OPENED_AT = LocalDateTime.of(2026, 12, 1, 10, 30);

    @Test
    void createsOpenOrderUsingTheAuthenticatedAccount() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
        SessionManager sessions = session(RoleCode.STAFF);
        MemoryOrders rows = new MemoryOrders();
        rows.results.put(9L, created(order(40, 9, 2, OPENED_AT)));

        FoodOrder order = service(rows, accounts, sessions).openOrCreateForTable(9);

        assertEquals(40, order.id());
        assertEquals(9, order.tableId());
        assertEquals(2, order.createdBy());
        assertEquals(OrderStatus.OPEN, order.status());
        assertEquals(OPENED_AT, order.openedAt());
        assertEquals(1, rows.createCalls);
        assertEquals(2, rows.lastCreatedBy);
    }

    @Test
    void reopensExistingOrderWithoutChangingItsCreatorOrOpeningTime() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
        MemoryOrders rows = new MemoryOrders();
        FoodOrder original = order(77, 9, 1, OPENED_AT);
        rows.results.put(9L, existing(original));

        FoodOrder reopened = service(rows, accounts, session(RoleCode.STAFF)).openOrCreateForTable(9);

        assertSame(original, reopened);
        assertEquals(1, reopened.createdBy());
        assertEquals(OPENED_AT, reopened.openedAt());
        assertEquals(0, rows.createCalls);
    }

    @Test
    void reportsMissingAndInactiveTablesWithoutCreatingOrders() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
        MemoryOrders rows = new MemoryOrders();
        OrderService service = service(rows, accounts, session(RoleCode.ADMIN));

        rows.results.put(1L, result(OrderOpenResult.Status.TABLE_NOT_FOUND));
        assertEquals("Không tìm thấy bàn.", assertThrows(BusinessException.class,
                () -> service.openOrCreateForTable(1)).getMessage());
        rows.results.put(2L, result(OrderOpenResult.Status.TABLE_INACTIVE));
        assertTrue(assertThrows(BusinessException.class, () -> service.openOrCreateForTable(2))
                .getMessage().contains("ngừng hoạt động"));
        assertEquals(0, rows.createCalls);
    }

    @Test
    void rejectsInvalidTableIdsAndMultipleOpenOrderInconsistency() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
        MemoryOrders rows = new MemoryOrders();
        OrderService service = service(rows, accounts, session(RoleCode.ADMIN));

        assertThrows(BusinessException.class, () -> service.openOrCreateForTable(0));
        rows.results.put(3L, result(OrderOpenResult.Status.MULTIPLE_OPEN_ORDERS));
        BusinessException inconsistent = assertThrows(BusinessException.class,
                () -> service.openOrCreateForTable(3));
        assertTrue(inconsistent.getMessage().contains("nhiều đơn hàng OPEN"));
        rows.integrityFailure = true;
        assertTrue(assertThrows(BusinessException.class, () -> service.findOpenByTableId(3))
                .getMessage().contains("nhiều đơn hàng OPEN"));
        assertEquals(0, rows.createCalls);
    }

    @Test
    void doesNotTreatClosedOrdersAsOpen() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
        MemoryOrders rows = new MemoryOrders();
        rows.results.put(4L, created(order(88, 4, 1, OPENED_AT)));

        FoodOrder opened = service(rows, accounts, session(RoleCode.ADMIN)).openOrCreateForTable(4);

        assertEquals(OrderStatus.OPEN, opened.status());
        assertEquals(1, rows.createCalls);

        LocalDateTime closedAt = OPENED_AT.plusHours(2);
        rows.results.put(6L, existing(new FoodOrder(92, 6, 1, OrderStatus.PAID, OPENED_AT, closedAt)));
        assertTrue(assertThrows(BusinessException.class, () -> service(rows, accounts, session(RoleCode.ADMIN))
                .openOrCreateForTable(6)).getMessage().contains("Dữ liệu bất nhất"));
        assertTrue(assertThrows(BusinessException.class, () -> service(rows, accounts, session(RoleCode.ADMIN))
                .findOpenByTableId(6)).getMessage().contains("Dữ liệu bất nhất"));
    }

    @Test
    void rejectsAnonymousAndInvalidatedAccountsAndAllowsAdminAndStaff() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
        MemoryOrders rows = new MemoryOrders();
        OrderService anonymous = service(rows, accounts, new SessionManager());
        assertThrows(SecurityException.class, () -> anonymous.openOrCreateForTable(8));

        SessionManager invalidated = session(RoleCode.STAFF);
        accounts.rows.remove(2L);
        assertThrows(SecurityException.class, () -> service(rows, accounts, invalidated).openOrCreateForTable(8));
        assertTrue(invalidated.current().isEmpty());

        var activeAccounts = new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
        MemoryOrders adminRows = new MemoryOrders();
        adminRows.results.put(5L, created(order(90, 5, 1, OPENED_AT)));
        assertEquals(1, service(adminRows, activeAccounts, session(RoleCode.ADMIN))
                .openOrCreateForTable(5).createdBy());
        MemoryOrders staffRows = new MemoryOrders();
        staffRows.results.put(8L, created(order(91, 8, 2, OPENED_AT)));
        assertEquals(2, service(staffRows, activeAccounts, session(RoleCode.STAFF))
                .openOrCreateForTable(8).createdBy());
    }

    @Test
    void rejectsRoleChangesAndRolesWithoutSalesPermission() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
        SessionManager changed = session(RoleCode.STAFF);
        accounts.updateProfile(2, "Nhân viên demo", 1, 1);
        assertThrows(SecurityException.class,
                () -> service(new MemoryOrders(), accounts, changed).openOrCreateForTable(1));
        assertTrue(changed.current().isEmpty());

        UserSession invalidRole = new UserSession(1, "admin", "Quản trị demo", null);
        SessionManager sessions = new SessionManager();
        sessions.start(invalidRole);
        assertThrows(SecurityException.class,
                () -> service(new MemoryOrders(), accounts, sessions).openOrCreateForTable(1));
    }

    @Test
    void surfacesRepositoryFailuresAndLockConflictsClearly() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
        MemoryOrders rows = new MemoryOrders();
        rows.failure = new SQLException("database unavailable", "08001");
        assertEquals("08001", assertThrows(SQLException.class,
                () -> service(rows, accounts, session(RoleCode.ADMIN)).openOrCreateForTable(1)).getSQLState());

        rows.failure = new SQLException("lock wait timeout", "HY000", 1205);
        assertTrue(assertThrows(BusinessException.class,
                () -> service(rows, accounts, session(RoleCode.ADMIN)).openOrCreateForTable(1))
                .getMessage().contains("đồng thời"));
    }

    @Test
    void returnsOrderDetailsThroughTheAuthorizedService() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
        MemoryOrders rows = new MemoryOrders();
        rows.orders.put(5L, order(5, 9, 1, OPENED_AT));
        rows.details.put(5L, List.of(new OrderDetail(1, 5, 12, "Phở", 2,
                new BigDecimal("75.00"), "Ít hành")));

        List<OrderDetail> details = service(rows, accounts, session(RoleCode.ADMIN)).findDetailsByOrderId(5);

        assertEquals(1, details.size());
        assertEquals(new BigDecimal("75.00"), details.getFirst().unitPrice());
    }

    @Test
    void returnsNotFoundForMissingOrderDetails() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
        assertEquals("Không tìm thấy đơn hàng.", assertThrows(BusinessException.class,
                () -> service(new MemoryOrders(), accounts, session(RoleCode.ADMIN)).findDetailsByOrderId(5))
                .getMessage());
    }

    @Test
    void addsPersistedLineFromRepositoryAndValidatesQuantity() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
        MemoryOrders rows = new MemoryOrders();
        OrderDetail saved = new OrderDetail(501, 8, 12, "Phở", 2,
                new BigDecimal("68.25"), null);
        rows.addResult = new OrderItemAddResult(OrderItemAddResult.Status.MERGED, saved);
        OrderService service = service(rows, accounts, session(RoleCode.STAFF));

        OrderDetail result = service.addFoodToOpenOrder(8, 12, 1);

        assertSame(saved, result);
        assertEquals(8, rows.lastAddOrderId);
        assertEquals(12, rows.lastAddFoodId);
        assertEquals(1, rows.lastAddQuantity);
        assertEquals(new BigDecimal("68.25"), result.unitPrice(),
                "The service returns the persisted backend price snapshot");
        assertThrows(BusinessException.class, () -> service.addFoodToOpenOrder(8, 12, 0));
        assertThrows(BusinessException.class, () -> service.addFoodToOpenOrder(8, 12, 1001));
        assertThrows(BusinessException.class, () -> service.addFoodToOpenOrder(0, 12, 1));
        assertThrows(BusinessException.class, () -> service.addFoodToOpenOrder(8, 0, 1));
    }

    @Test
    void summarizesUsingSnapshotPricesAndZeroForAnEmptyOrder() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
        MemoryOrders rows = new MemoryOrders();
        FoodOrder order = order(5, 9, 1, OPENED_AT);
        rows.orders.put(5L, order);
        rows.details.put(5L, List.of(new OrderDetail(1, 5, 12, "Phở", 2,
                new BigDecimal("75.00"), null), new OrderDetail(2, 5, 13, "Trà", 1,
                new BigDecimal("12.50"), null)));

        OrderSummary summary = service(rows, accounts, session(RoleCode.STAFF)).findSummaryByOrderId(5);
        assertEquals(new BigDecimal("162.50"), summary.subtotal());
        assertEquals(2, summary.details().size());
        assertEquals(new BigDecimal("150.00"), summary.details().getFirst().lineTotal());
        rows.details.put(5L, List.of());
        assertEquals(new BigDecimal("0.00"),
                service(rows, accounts, session(RoleCode.STAFF)).findSummaryByOrderId(5).subtotal());
    }

    @Test
    void validatesRelativeQuantityAndNormalizesUnicodeNotesAtServiceBoundary() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
        MemoryOrders rows = new MemoryOrders();
        OrderDetail updated = new OrderDetail(44, 8, 12, "Phở snapshot", 3,
                new BigDecimal("68.25"), null);
        rows.mutationResult = new OrderDetailMutationResult(OrderDetailMutationResult.Status.UPDATED, updated);
        OrderService service = service(rows, accounts, session(RoleCode.STAFF));

        assertSame(updated, service.changeDetailQuantity(8, 44, 1));
        assertEquals(1, rows.lastDelta);
        assertThrows(BusinessException.class, () -> service.changeDetailQuantity(8, 44, 0));
        service.updateDetailNote(8, 44, "  ít cay 🌶️  ");
        assertEquals("ít cay 🌶️", rows.lastNote);
        service.updateDetailNote(8, 44, "   ");
        assertNull(rows.lastNote);
        assertThrows(BusinessException.class, () -> service.updateDetailNote(8, 44, "x".repeat(256)));
        rows.mutationResult = new OrderDetailMutationResult(OrderDetailMutationResult.Status.DELETED, null);
        assertDoesNotThrow(() -> service.deleteDetail(8, 44));
    }

    @Test
    void detailUpdatesRequireCurrentAuthorizedAccountAndTranslateLockConflicts() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
        MemoryOrders rows = new MemoryOrders();
        SessionManager anonymous = new SessionManager();
        assertThrows(SecurityException.class,
                () -> service(rows, accounts, anonymous).changeDetailQuantity(1, 1, 1));

        SessionManager inactive = session(RoleCode.STAFF);
        accounts.setActive(2, false, 1);
        assertThrows(SecurityException.class,
                () -> service(rows, accounts, inactive).deleteDetail(1, 1));

        accounts.setActive(2, true, 1);
        rows.failure = new SQLException("deadlock", "40001", 1213);
        assertTrue(assertThrows(BusinessException.class,
                () -> service(rows, accounts, session(RoleCode.STAFF)).updateDetailNote(1, 1, null))
                .getMessage().contains("đồng thời"));
    }

    @Test
    void mapsClosedOrderUnavailableFoodAndInactiveCategoryResults() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
        MemoryOrders rows = new MemoryOrders();
        OrderService service = service(rows, accounts, session(RoleCode.ADMIN));

        rows.addResult = addResult(OrderItemAddResult.Status.ORDER_NOT_OPEN);
        assertTrue(assertThrows(BusinessException.class, () -> service.addFoodToOpenOrder(1, 2, 1))
                .getMessage().contains("đã đóng"));
        rows.addResult = addResult(OrderItemAddResult.Status.FOOD_NOT_AVAILABLE);
        assertTrue(assertThrows(BusinessException.class, () -> service.addFoodToOpenOrder(1, 2, 1))
                .getMessage().contains("ngừng kinh doanh"));
        rows.addResult = addResult(OrderItemAddResult.Status.CATEGORY_INACTIVE);
        assertTrue(assertThrows(BusinessException.class, () -> service.addFoodToOpenOrder(1, 2, 1))
                .getMessage().contains("Danh mục"));
    }

    @Test
    void salesServicePropagatesDatabaseErrorsAndMapsTransactionConflicts() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
        MemoryOrders rows = new MemoryOrders();
        OrderService service = service(rows, accounts, session(RoleCode.STAFF));

        rows.failure = new SQLException("database unavailable", "08001");
        assertEquals("08001", assertThrows(SQLException.class,
                () -> service.addFoodToOpenOrder(1, 2, 1)).getSQLState());
        rows.failure = new SQLException("deadlock", "40001", 1213);
        assertTrue(assertThrows(BusinessException.class, () -> service.addFoodToOpenOrder(1, 2, 1))
                .getMessage().contains("đồng thời"));
    }

    @Test
    void addingFoodRequiresAValidAdminOrStaffSession() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
        MemoryOrders rows = new MemoryOrders();
        OrderService anonymous = service(rows, accounts, new SessionManager());
        assertThrows(SecurityException.class, () -> anonymous.addFoodToOpenOrder(1, 2, 1));

        SessionManager invalidated = session(RoleCode.STAFF);
        accounts.rows.remove(2L);
        assertThrows(SecurityException.class,
                () -> service(rows, accounts, invalidated).addFoodToOpenOrder(1, 2, 1));
        assertTrue(invalidated.current().isEmpty());

        SessionManager noSalesRole = new SessionManager();
        noSalesRole.start(new UserSession(1, "manager", "Quản lý", null));
        assertThrows(SecurityException.class,
                () -> service(rows, accounts, noSalesRole).addFoodToOpenOrder(1, 2, 1));
        assertEquals(0, rows.lastAddOrderId, "Rejected calls must not reach the repository");
    }

    private static OrderService service(MemoryOrders rows,
                                        AuthenticationServiceTest.MemoryAccounts accounts,
                                        SessionManager sessions) {
        return new OrderService(rows, accounts, sessions);
    }

    private static SessionManager session(RoleCode role) {
        SessionManager sessions = new SessionManager();
        sessions.start(new UserSession(role == RoleCode.ADMIN ? 1 : 2,
                role == RoleCode.ADMIN ? "admin" : "staff", "Nhân viên", role));
        return sessions;
    }

    private static FoodOrder order(long id, long tableId, long createdBy, LocalDateTime openedAt) {
        return new FoodOrder(id, tableId, createdBy, OrderStatus.OPEN, openedAt, null);
    }

    private static OrderOpenResult created(FoodOrder order) {
        return new OrderOpenResult(OrderOpenResult.Status.CREATED, order);
    }

    private static OrderOpenResult existing(FoodOrder order) {
        return new OrderOpenResult(OrderOpenResult.Status.EXISTING, order);
    }

    private static OrderOpenResult result(OrderOpenResult.Status status) {
        return new OrderOpenResult(status, null);
    }

    private static OrderItemAddResult addResult(OrderItemAddResult.Status status) {
        return new OrderItemAddResult(status, null);
    }

    private static final class MemoryOrders implements OrderRepository {
        final Map<Long, OrderOpenResult> results = new HashMap<>();
        final Map<Long, FoodOrder> orders = new HashMap<>();
        final Map<Long, List<OrderDetail>> details = new HashMap<>();
        SQLException failure;
        boolean integrityFailure;
        int createCalls;
        long lastCreatedBy;
        OrderItemAddResult addResult = addResult(OrderItemAddResult.Status.ORDER_NOT_FOUND);
        long lastAddOrderId;
        long lastAddFoodId;
        int lastAddQuantity;
        OrderDetailMutationResult mutationResult = new OrderDetailMutationResult(
                OrderDetailMutationResult.Status.DETAIL_NOT_FOUND, null);
        int lastDelta;
        String lastNote;

        @Override public Optional<FoodOrder> findById(long orderId) throws SQLException {
            checkFailure();
            return Optional.ofNullable(orders.get(orderId));
        }
        @Override public Optional<FoodOrder> findOpenByTableId(long tableId) {
            if (integrityFailure) throw new com.foodmanagement.dao.OrderDataIntegrityException(
                    "Dữ liệu bất nhất: bàn đang có nhiều đơn hàng OPEN.");
            return results.containsKey(tableId) && results.get(tableId).order() != null
                    ? Optional.of(results.get(tableId).order()) : Optional.empty();
        }
        @Override public boolean hasOpenOrder(long tableId) throws SQLException {
            checkFailure();
            return findOpenByTableId(tableId).isPresent();
        }
        @Override public List<OrderDetail> findDetailsByOrderId(long orderId) throws SQLException {
            checkFailure();
            return details.getOrDefault(orderId, List.of());
        }
        @Override public OrderPricingSnapshot findPricingSnapshotByOrderId(long orderId) throws SQLException {
            checkFailure();
            FoodOrder order = orders.get(orderId);
            if (order == null) return null;
            List<OrderPricingSnapshot.Line> lines = details.getOrDefault(orderId, List.of()).stream()
                    .map(detail -> new OrderPricingSnapshot.Line(detail, null, null)).toList();
            return new OrderPricingSnapshot(order, lines, OPENED_AT);
        }
        @Override public OrderOpenResult openOrCreateForTable(long tableId, long createdBy) throws SQLException {
            checkFailure();
            OrderOpenResult result = results.getOrDefault(tableId,
                    new OrderOpenResult(OrderOpenResult.Status.TABLE_NOT_FOUND, null));
            if (result.status() == OrderOpenResult.Status.CREATED) {
                createCalls++;
                lastCreatedBy = createdBy;
                orders.put(result.order().id(), result.order());
            }
            return result;
        }
        @Override public OrderItemAddResult addFoodToOpenOrder(long orderId, long foodId, int quantity)
                throws SQLException {
            checkFailure();
            lastAddOrderId = orderId;
            lastAddFoodId = foodId;
            lastAddQuantity = quantity;
            return addResult;
        }
        @Override public OrderDetailMutationResult changeDetailQuantity(long orderId, long detailId, int delta)
                throws SQLException {
            checkFailure();
            lastDelta = delta;
            return mutationResult;
        }
        @Override public OrderDetailMutationResult updateDetailNote(long orderId, long detailId, String note)
                throws SQLException {
            checkFailure();
            lastNote = note;
            return mutationResult;
        }
        @Override public OrderDetailMutationResult deleteDetail(long orderId, long detailId) throws SQLException {
            checkFailure();
            return mutationResult;
        }
        private void checkFailure() throws SQLException {
            if (failure != null) throw failure;
        }
    }
}
