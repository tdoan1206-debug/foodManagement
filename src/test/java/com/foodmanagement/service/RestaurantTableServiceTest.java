package com.foodmanagement.service;

import com.foodmanagement.dao.RestaurantTableDeleteResult;
import com.foodmanagement.dao.RestaurantTableRepository;
import com.foodmanagement.dao.RestaurantTableStateChangeResult;
import com.foodmanagement.dao.RestaurantTableUpdateResult;
import com.foodmanagement.model.RestaurantTable;
import com.foodmanagement.model.RestaurantTableStatus;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RestaurantTableServiceTest {
    @Test
    void adminCanCreateUpdateChangeStateAndDeleteAnUnusedTable() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
        SessionManager sessions = session(RoleCode.ADMIN);
        MemoryTables rows = new MemoryTables();
        RestaurantTableService service = new RestaurantTableService(rows, accounts, sessions);

        RestaurantTable created = service.create("  Bàn mới  ", 100, "  Gần cửa sổ  ");
        assertEquals("Bàn mới", created.name());
        assertEquals(100, created.capacity());
        assertEquals("Gần cửa sổ", created.note());
        assertTrue(created.active());
        assertEquals(RestaurantTableStatus.AVAILABLE, created.serviceStatus());

        RestaurantTable updated = service.update(created.id(), "Bàn đã sửa", 1, "   ");
        assertEquals("Bàn đã sửa", updated.name());
        assertEquals(1, updated.capacity());
        assertNull(updated.note());
        assertTrue(updated.active());

        service.deactivate(created.id());
        assertEquals(RestaurantTableStatus.INACTIVE, service.findById(created.id()).orElseThrow().serviceStatus());
        service.activate(created.id());
        assertEquals(RestaurantTableStatus.AVAILABLE, service.findById(created.id()).orElseThrow().serviceStatus());
        service.delete(created.id());
        assertTrue(service.findById(created.id()).isEmpty());
    }

    @Test
    void validatesNamesCapacityNotesAndMissingIds() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
        RestaurantTableService service = new RestaurantTableService(new MemoryTables(), accounts, session(RoleCode.ADMIN));

        assertThrows(BusinessException.class, () -> service.create(null, 4, null));
        assertThrows(BusinessException.class, () -> service.create("", 4, null));
        assertThrows(BusinessException.class, () -> service.create("   ", 4, null));
        assertThrows(BusinessException.class, () -> service.create("x".repeat(51), 4, null));
        assertThrows(BusinessException.class, () -> service.create("Bàn mới", 0, null));
        assertThrows(BusinessException.class, () -> service.create("Bàn mới", 101, null));
        assertThrows(BusinessException.class, () -> service.create("Bàn mới", 4, "x".repeat(256)));
        assertThrows(BusinessException.class, () -> service.create("BÀN TRỐNG", 4, null));
        assertThrows(BusinessException.class, () -> service.update(1, "Bàn đang phục vụ", 4, null));

        RestaurantTable unchangedName = service.update(1, " Bàn trống ", 8, null);
        assertEquals("Bàn trống", unchangedName.name());
        assertEquals(8, unchangedName.capacity());
        assertThrows(BusinessException.class, () -> service.update(Long.MAX_VALUE, "Tên hợp lệ", 4, null));
        assertThrows(BusinessException.class, () -> service.update(0, "Tên hợp lệ", 4, null));
        assertThrows(BusinessException.class, () -> service.delete(Long.MAX_VALUE));
        assertThrows(BusinessException.class, () -> service.deactivate(Long.MAX_VALUE));
        assertThrows(BusinessException.class, () -> service.activate(Long.MAX_VALUE));
    }

    @Test
    void preservesServingAndHistoricalOrdersAcrossTableOperations() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
        MemoryTables rows = new MemoryTables();
        RestaurantTableService service = new RestaurantTableService(rows, accounts, session(RoleCode.ADMIN));

        BusinessException openDeactivate = assertThrows(BusinessException.class, () -> service.deactivate(2));
        assertTrue(openDeactivate.getMessage().contains("đơn phục vụ"));
        assertThrows(BusinessException.class, () -> service.delete(2));
        RestaurantTable renamedWhileOccupied = service.update(2, "Bàn đang phục vụ đã sửa", 6, null);
        assertTrue(renamedWhileOccupied.hasOpenOrder());
        assertEquals(RestaurantTableStatus.OCCUPIED, renamedWhileOccupied.serviceStatus());

        BusinessException inconsistent = assertThrows(BusinessException.class, () -> service.activate(4));
        assertTrue(inconsistent.getMessage().contains("bất nhất"));
        assertThrows(BusinessException.class, () -> service.deactivate(4));
        assertThrows(BusinessException.class, () -> service.update(4, "Không tự sửa", 8, null));
        BusinessException inconsistentDelete = assertThrows(BusinessException.class, () -> service.delete(4));
        assertTrue(inconsistentDelete.getMessage().contains("bất nhất"));
        assertEquals("Bàn bất nhất", service.findById(4).orElseThrow().name());
        assertTrue(service.findById(4).orElseThrow().hasInactiveOpenOrder());

        service.deactivate(5);
        assertEquals(RestaurantTableStatus.INACTIVE, service.findById(5).orElseThrow().serviceStatus());
        BusinessException historical = assertThrows(BusinessException.class, () -> service.delete(5));
        assertTrue(historical.getMessage().contains("bảo toàn lịch sử"));
        assertTrue(rows.hasOrderHistory(5));
    }

    @Test
    void staffCanReadButCannotWriteAndAnonymousOrStaleSessionsAreRejected() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
        MemoryTables rows = new MemoryTables();
        SessionManager staffSession = session(RoleCode.STAFF);
        RestaurantTableService staffService = new RestaurantTableService(rows, accounts, staffSession);

        assertFalse(staffService.findAll().isEmpty());
        assertFalse(staffService.search("trống", RestaurantTableStatus.AVAILABLE).isEmpty());
        assertTrue(staffService.findStatusInconsistencies().stream().anyMatch(RestaurantTable::hasInactiveOpenOrder));
        assertThrows(SecurityException.class, () -> staffService.create("Không được phép", 4, null));
        assertThrows(SecurityException.class, () -> staffService.update(1, "Không được phép", 4, null));
        assertThrows(SecurityException.class, () -> staffService.deactivate(1));
        assertThrows(SecurityException.class, () -> staffService.activate(3));
        assertThrows(SecurityException.class, () -> staffService.delete(1));

        SessionManager anonymous = new SessionManager();
        RestaurantTableService anonymousService = new RestaurantTableService(rows, accounts, anonymous);
        assertThrows(SecurityException.class, anonymousService::findAll);
        assertThrows(SecurityException.class, () -> anonymousService.search(null, null));

        SessionManager staleSession = session(RoleCode.ADMIN);
        accounts.rows.remove(1L);
        RestaurantTableService staleService = new RestaurantTableService(rows, accounts, staleSession);
        assertThrows(SecurityException.class, staleService::findAll);
        assertTrue(staleSession.current().isEmpty());
    }

    @Test
    void translatesUniqueConstraintRacesIntoBusinessErrors() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(new PasswordHasher());
        MemoryTables rows = new MemoryTables();
        rows.duplicateOnCreate = true;
        RestaurantTableService service = new RestaurantTableService(rows, accounts, session(RoleCode.ADMIN));

        BusinessException duplicate = assertThrows(BusinessException.class,
                () -> service.create("Tên bị trùng đồng thời", 4, null));
        assertEquals("Tên bàn đã tồn tại.", duplicate.getMessage());
    }

    private static SessionManager session(RoleCode role) {
        SessionManager sessions = new SessionManager();
        long id = role == RoleCode.ADMIN ? 1 : 2;
        String username = role == RoleCode.ADMIN ? "admin" : "staff";
        sessions.start(new UserSession(id, username, role == RoleCode.ADMIN ? "Quản trị demo" : "Nhân viên demo", role));
        return sessions;
    }

    private static final class MemoryTables implements RestaurantTableRepository {
        private final Map<Long, RestaurantTable> rows = new LinkedHashMap<>();
        private final Set<Long> history = new java.util.HashSet<>(Set.of(5L));
        private long nextId = 6;
        private boolean duplicateOnCreate;

        private MemoryTables() {
            rows.put(1L, table(1, "Bàn trống", true, false));
            rows.put(2L, table(2, "Bàn đang phục vụ", true, true));
            rows.put(3L, table(3, "Bàn ngừng", false, false));
            rows.put(4L, table(4, "Bàn bất nhất", false, true));
            rows.put(5L, table(5, "Bàn lịch sử", true, false));
        }

        @Override public List<RestaurantTable> findAll() { return List.copyOf(rows.values()); }
        @Override public Optional<RestaurantTable> findById(long id) { return Optional.ofNullable(rows.get(id)); }

        @Override
        public List<RestaurantTable> search(String name, RestaurantTableStatus status) {
            String query = name == null ? null : name.toLowerCase(Locale.ROOT);
            return rows.values().stream()
                    .filter(table -> query == null || table.name().toLowerCase(Locale.ROOT).contains(query))
                    .filter(table -> status == null || table.serviceStatus() == status)
                    .toList();
        }

        @Override
        public boolean hasOpenOrder(long tableId) {
            RestaurantTable table = rows.get(tableId);
            return table != null && table.hasOpenOrder();
        }

        @Override public boolean hasOrderHistory(long tableId) { return history.contains(tableId); }

        @Override
        public boolean nameExists(String name, Long exceptId) {
            return rows.values().stream().anyMatch(table -> !java.util.Objects.equals(exceptId, table.id())
                    && table.name().equalsIgnoreCase(name));
        }

        @Override
        public List<RestaurantTable> findStatusInconsistencies() {
            return rows.values().stream().filter(RestaurantTable::hasInactiveOpenOrder).toList();
        }

        @Override
        public long create(String name, int capacity, String note) throws SQLException {
            if (duplicateOnCreate) throw new SQLException("duplicate", "23000", 1062);
            long id = nextId++;
            rows.put(id, new RestaurantTable(id, name, capacity, note, true, false, LocalDateTime.now()));
            return id;
        }

        @Override
        public RestaurantTableUpdateResult updateDetails(long id, String name, int capacity, String note) {
            RestaurantTable old = rows.get(id);
            if (old == null) return RestaurantTableUpdateResult.NOT_FOUND;
            if (!old.active() && old.hasOpenOrder()) return RestaurantTableUpdateResult.INACTIVE_WITH_OPEN_ORDER;
            rows.put(id, new RestaurantTable(id, name, capacity, note, old.active(), old.occupied(), old.createdAt()));
            return RestaurantTableUpdateResult.UPDATED;
        }

        @Override
        public RestaurantTableStateChangeResult deactivate(long id) {
            RestaurantTable old = rows.get(id);
            if (old == null) return RestaurantTableStateChangeResult.NOT_FOUND;
            if (!old.active() && old.hasOpenOrder()) return RestaurantTableStateChangeResult.INACTIVE_WITH_OPEN_ORDER;
            if (old.active() && old.hasOpenOrder()) return RestaurantTableStateChangeResult.HAS_OPEN_ORDER;
            if (!old.active()) return RestaurantTableStateChangeResult.ALREADY_IN_STATE;
            rows.put(id, withActive(old, false));
            return RestaurantTableStateChangeResult.CHANGED;
        }

        @Override
        public RestaurantTableStateChangeResult activate(long id) {
            RestaurantTable old = rows.get(id);
            if (old == null) return RestaurantTableStateChangeResult.NOT_FOUND;
            if (!old.active() && old.hasOpenOrder()) return RestaurantTableStateChangeResult.INACTIVE_WITH_OPEN_ORDER;
            if (old.active()) return RestaurantTableStateChangeResult.ALREADY_IN_STATE;
            rows.put(id, withActive(old, true));
            return RestaurantTableStateChangeResult.CHANGED;
        }

        @Override
        public RestaurantTableDeleteResult deleteIfUnused(long id) {
            RestaurantTable old = rows.get(id);
            if (old == null) return RestaurantTableDeleteResult.NOT_FOUND;
            if (old.hasOpenOrder()) return old.active() ? RestaurantTableDeleteResult.HAS_OPEN_ORDER
                    : RestaurantTableDeleteResult.INACTIVE_WITH_OPEN_ORDER;
            if (history.contains(id)) return RestaurantTableDeleteResult.HAS_ORDER_HISTORY;
            rows.remove(id);
            return RestaurantTableDeleteResult.DELETED;
        }

        private static RestaurantTable withActive(RestaurantTable table, boolean active) {
            return new RestaurantTable(table.id(), table.name(), table.capacity(), table.note(), active,
                    table.occupied(), table.createdAt());
        }

        private static RestaurantTable table(long id, String name, boolean active, boolean occupied) {
            return new RestaurantTable(id, name, 4, null, active, occupied, LocalDateTime.now());
        }
    }
}
