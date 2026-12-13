package com.foodmanagement.service;

import com.foodmanagement.dao.CategoryRepository;
import com.foodmanagement.dao.CategoryDeactivationResult;
import com.foodmanagement.model.Category;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CategoryServiceTest {
    private final PasswordHasher passwords = new PasswordHasher();

    @Test
    void adminCanManageCategoriesAndValidationUsesSchemaLimits() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(passwords);
        SessionManager sessions = new SessionManager();
        sessions.start(new UserSession(1, "admin", "Quản trị demo", RoleCode.ADMIN));
        MemoryCategories rows = new MemoryCategories();
        CategoryService service = new CategoryService(rows, accounts, sessions);

        Category created = service.create("  Nhóm mới  ", "  Mô tả  ");
        assertEquals("Nhóm mới", created.name());
        assertEquals("Mô tả", created.description());
        assertTrue(created.active());
        assertEquals(created, service.findById(created.id()).orElseThrow());

        service.update(created.id(), "Nhóm mới", "   ");
        assertNull(service.findById(created.id()).orElseThrow().description());
        assertThrows(BusinessException.class, () -> service.create("   ", null));
        assertThrows(BusinessException.class, () -> service.create("x".repeat(81), null));
        assertThrows(BusinessException.class, () -> service.create("Mô tả quá dài", "x".repeat(256)));
        assertThrows(BusinessException.class, () -> service.create("Nhóm mới", null));
        assertThrows(BusinessException.class, () -> service.update(created.id(), "Nhóm khác", "x".repeat(256)));

        Category other = service.create("Nhóm thứ hai", null);
        assertThrows(BusinessException.class, () -> service.update(other.id(), "Nhóm mới", null));
        assertTrue(service.search("Nhóm", true).size() >= 2);
        assertTrue(service.findAll().size() >= service.findActive().size());
        assertTrue(service.findActive().stream().allMatch(Category::active));

        service.deactivate(created.id());
        assertTrue(service.findById(created.id()).isPresent());
        assertEquals(List.of(created.id()), service.search("Nhóm mới", false).stream().map(Category::id).toList());
        service.activate(created.id());
        assertTrue(service.findById(created.id()).orElseThrow().active());
    }

    @Test
    void hardDeleteRequiresNoFoodReferencesAndUniqueRaceIsTranslated() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(passwords);
        SessionManager sessions = adminSession();
        MemoryCategories rows = new MemoryCategories();
        CategoryService service = new CategoryService(rows, accounts, sessions);

        assertTrue(service.hasFoods(1));
        BusinessException referenced = assertThrows(BusinessException.class, () -> service.delete(1));
        assertTrue(referenced.getMessage().contains("đang được món ăn sử dụng"));
        Category unused = service.create("Có thể xóa", null);
        assertFalse(service.hasFoods(unused.id()));
        service.delete(unused.id());
        assertTrue(service.findById(unused.id()).isEmpty());

        rows.duplicateOnCreate = true;
        BusinessException duplicate = assertThrows(BusinessException.class, () -> service.create("Trùng do race", null));
        assertEquals("Tên danh mục đã tồn tại.", duplicate.getMessage());
    }

    @Test
    void deactivationRejectsAvailableFoodsWithoutChangingCategoryOrFoodState() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(passwords);
        SessionManager sessions = adminSession();
        MemoryCategories rows = new MemoryCategories();
        CategoryService service = new CategoryService(rows, accounts, sessions);

        BusinessException blocked = assertThrows(BusinessException.class, () -> service.deactivate(1));
        assertEquals("Không thể ngừng sử dụng danh mục vì vẫn còn món ăn đang bán. "
                + "Vui lòng ngừng bán hoặc chuyển danh mục của các món ăn trước.", blocked.getMessage());
        assertTrue(service.findById(1).orElseThrow().active());
        assertTrue(service.hasAvailableFoods(1));

        rows.availableFoodReferences = Set.of();
        assertTrue(service.hasFoods(1));
        assertFalse(service.hasAvailableFoods(1));
        service.deactivate(1);
        assertFalse(service.findById(1).orElseThrow().active());
        assertTrue(service.hasFoods(1), "Inactive foods must continue referencing the category");
    }

    @Test
    void staffAndAnonymousSessionsCannotManageCategories() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(passwords);
        SessionManager sessions = new SessionManager();
        CategoryService service = new CategoryService(new MemoryCategories(), accounts, sessions);

        assertThrows(SecurityException.class, service::findAll);
        sessions.start(new UserSession(2, "staff", "Nhân viên demo", RoleCode.STAFF));
        assertTrue(service.findActiveForSales().stream().allMatch(Category::active));
        assertThrows(SecurityException.class, service::findActive);
        assertThrows(SecurityException.class, () -> service.create("Không được phép", null));
        assertThrows(SecurityException.class, () -> service.deactivate(1));
    }

    @Test
    void staleAdminSessionIsEndedWhenDatabaseRoleChanges() throws Exception {
        var accounts = new AuthenticationServiceTest.MemoryAccounts(passwords);
        accounts.add(4, 1, "second_admin", "Admin@123", "Quản trị thứ hai", true);
        SessionManager sessions = adminSession();
        accounts.updateProfile(1, "Quản trị demo", 2, 99);
        CategoryService service = new CategoryService(new MemoryCategories(), accounts, sessions);

        assertThrows(SecurityException.class, service::findAll);
        assertTrue(sessions.current().isEmpty());
    }

    private static SessionManager adminSession() {
        SessionManager sessions = new SessionManager();
        sessions.start(new UserSession(1, "admin", "Quản trị demo", RoleCode.ADMIN));
        return sessions;
    }

    private static final class MemoryCategories implements CategoryRepository {
        private final Map<Long, Category> rows = new LinkedHashMap<>();
        private long nextId = 3;
        private boolean duplicateOnCreate;
        private Set<Long> foodReferences = Set.of(1L);
        private Set<Long> availableFoodReferences = Set.of(1L);

        private MemoryCategories() {
            rows.put(1L, new Category(1, "Món chính", null, true, LocalDateTime.now()));
            rows.put(2L, new Category(2, "Đồ uống", null, true, LocalDateTime.now()));
        }

        @Override public List<Category> findAll() { return List.copyOf(rows.values()); }
        @Override public List<Category> findActive() { return rows.values().stream().filter(Category::active).toList(); }
        @Override public Optional<Category> findById(long id) { return Optional.ofNullable(rows.get(id)); }

        @Override
        public List<Category> search(String name, Boolean active) {
            return rows.values().stream()
                    .filter(value -> name == null || value.name().toLowerCase().contains(name.toLowerCase()))
                    .filter(value -> active == null || value.active() == active)
                    .toList();
        }

        @Override
        public boolean nameExists(String name, Long exceptId) {
            return rows.values().stream().anyMatch(value -> !java.util.Objects.equals(exceptId, value.id())
                    && value.name().equalsIgnoreCase(name));
        }

        @Override
        public long create(String name, String description) throws SQLException {
            if (duplicateOnCreate) throw new SQLException("duplicate", "23000", 1062);
            long id = nextId++;
            rows.put(id, new Category(id, name, description, true, LocalDateTime.now()));
            return id;
        }

        @Override
        public boolean update(long id, String name, String description) {
            Category old = rows.get(id);
            if (old == null) return false;
            rows.put(id, new Category(id, name, description, old.active(), old.createdAt()));
            return true;
        }

        @Override
        public boolean setActive(long id, boolean active) {
            Category old = rows.get(id);
            if (old == null) return false;
            rows.put(id, new Category(id, old.name(), old.description(), active, old.createdAt()));
            return true;
        }

        @Override public boolean hasFoods(long id) { return foodReferences.contains(id); }
        @Override public boolean hasAvailableFoods(long id) { return availableFoodReferences.contains(id); }

        @Override
        public CategoryDeactivationResult deactivateIfNoAvailableFoods(long id) {
            Category category = rows.get(id);
            if (category == null) return CategoryDeactivationResult.NOT_FOUND;
            if (hasAvailableFoods(id)) return CategoryDeactivationResult.HAS_AVAILABLE_FOODS;
            rows.put(id, new Category(id, category.name(), category.description(), false, category.createdAt()));
            return CategoryDeactivationResult.DEACTIVATED;
        }

        @Override public boolean delete(long id) { return rows.remove(id) != null; }
    }
}
