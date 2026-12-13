package com.foodmanagement.service;

import com.foodmanagement.dao.CategoryDeactivationResult;
import com.foodmanagement.dao.CategoryRepository;
import com.foodmanagement.dao.FoodPersistenceException;
import com.foodmanagement.dao.FoodRepository;
import com.foodmanagement.dao.PromotionRepository;
import com.foodmanagement.model.Category;
import com.foodmanagement.model.Food;
import com.foodmanagement.model.Promotion;
import com.foodmanagement.model.SalesMenuSnapshot;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.*;

class FoodServiceTest {
    @Test
    void adminCanManageFoodsAndValidationMatchesSchema() throws Exception {
        Fixture fixture = new Fixture();
        fixture.admin();

        Food created = fixture.service.create("  Món thử  ", 1, new BigDecimal("12.3"),
                "  Mô tả  ", "  images/test.png  ", 10L, true);
        assertEquals("Món thử", created.name());
        assertEquals(new BigDecimal("12.30"), created.price());
        assertEquals("Mô tả", created.description());
        assertEquals("images/test.png", created.imagePath());
        assertEquals(10L, created.promotionId());
        assertEquals(created, fixture.service.findById(created.id()).orElseThrow());

        Food second = fixture.service.create("Món không khuyến mại", 1, BigDecimal.ZERO,
                null, "  ", null, false);
        assertNull(second.promotionId());
        assertNull(second.description());
        assertNull(second.imagePath());
        assertTrue(fixture.service.findAll().stream().anyMatch(food -> food.id() == created.id()));
        assertTrue(fixture.service.findAvailable().stream().anyMatch(food -> food.id() == created.id()));
        assertFalse(fixture.service.findAvailable().stream().anyMatch(food -> food.id() == second.id()));
        assertTrue(fixture.service.search("Món thử", 1L, true).stream().anyMatch(food -> food.id() == created.id()));
        assertTrue(fixture.service.search(null, 1L, false).stream().anyMatch(food -> food.id() == second.id()));
        assertTrue(fixture.service.findCategories().stream().anyMatch(category -> category.id() == 2 && !category.active()));
        assertTrue(fixture.service.findPromotions().stream().anyMatch(promotion -> promotion.id() == 10));
        assertTrue(fixture.service.findPromotions().stream().anyMatch(promotion -> promotion.id() == 11));
        assertTrue(fixture.service.findUsablePromotions().stream().anyMatch(promotion -> promotion.id() == 10));
        assertFalse(fixture.service.findUsablePromotions().stream().anyMatch(promotion -> promotion.id() == 11));

        assertThrows(BusinessException.class, () -> fixture.service.create("   ", 1, BigDecimal.ONE,
                null, null, null, true));
        assertThrows(BusinessException.class, () -> fixture.service.create("x".repeat(121), 1, BigDecimal.ONE,
                null, null, null, true));
        assertThrows(BusinessException.class, () -> fixture.service.create("Mô tả dài", 1, BigDecimal.ONE,
                "x".repeat(501), null, null, true));
        assertThrows(BusinessException.class, () -> fixture.service.create("Đường dẫn dài", 1, BigDecimal.ONE,
                null, "x".repeat(501), null, true));
        assertThrows(BusinessException.class, () -> fixture.service.create("Giá âm", 1, new BigDecimal("-0.01"),
                null, null, null, true));
        assertThrows(BusinessException.class, () -> fixture.service.create("Sai scale", 1, new BigDecimal("1.001"),
                null, null, null, true));
        assertThrows(BusinessException.class, () -> fixture.service.create("Quá lớn", 1,
                new BigDecimal("10000000000.00"), null, null, null, true));
        assertThrows(BusinessException.class, () -> fixture.service.create("Danh mục thiếu", 999,
                BigDecimal.ONE, null, null, null, true));
        assertThrows(BusinessException.class, () -> fixture.service.create("Khuyến mại thiếu", 1,
                BigDecimal.ONE, null, null, 999L, true));
        assertThrows(BusinessException.class, () -> fixture.service.create("Khuyến mại hết hạn", 1,
                BigDecimal.ONE, null, null, 11L, true));
        assertThrows(BusinessException.class, () -> fixture.service.create("Món thử", 1,
                BigDecimal.ONE, null, null, null, true));
    }

    @Test
    void updateKeepsCurrentNameAllowsOptionalPromotionAndPreservesOldExpiredAssignment() throws Exception {
        Fixture fixture = new Fixture();
        fixture.admin();
        Food food = fixture.service.create("Cập nhật", 1, new BigDecimal("10.00"), null,
                null, 10L, true);
        assertTrue(fixture.service.findAvailable().stream().anyMatch(item -> item.id() == food.id()));
        fixture.promotions.expire(10L);

        Food updated = fixture.service.update(food.id(), "Cập nhật", 1, new BigDecimal("25.75"),
                "Mô tả mới", "images/new.png", 10L, true);
        assertEquals(food.name(), updated.name());
        assertEquals(new BigDecimal("25.75"), updated.price());
        assertEquals(10L, updated.promotionId());
        assertTrue(updated.available());
        assertTrue(fixture.service.findAvailable().stream().anyMatch(item -> item.id() == food.id()),
                "An expired promotion must not make an otherwise available food disappear from the menu");
        assertThrows(BusinessException.class, () -> fixture.service.create("Món gán ưu đãi cũ", 1,
                BigDecimal.ONE, null, null, 10L, true),
                "A new food assignment must reject a promotion that is no longer usable");

        updated = fixture.service.update(food.id(), "Tên đổi", 1, new BigDecimal("25.75"),
                null, null, null, true);
        assertNull(updated.promotionId());
        Food other = fixture.service.create("Tên khác", 1, BigDecimal.ONE, null, null, null, false);
        assertThrows(BusinessException.class, () -> fixture.service.update(food.id(), other.name(), 1,
                BigDecimal.ONE, null, null, null, false));
        assertThrows(BusinessException.class, () -> fixture.service.update(Long.MAX_VALUE, "Không có", 1,
                BigDecimal.ONE, null, null, null, false));
    }

    @Test
    void categoryAvailabilityRulesPreserveStoppedFoodsAndRejectSellingInInactiveCategories() throws Exception {
        Fixture fixture = new Fixture();
        fixture.admin();

        assertThrows(BusinessException.class, () -> fixture.service.create("Không bán được", 2,
                BigDecimal.ONE, null, null, null, true));
        Food stoppedInInactive = fixture.service.create("Ngừng trong danh mục tắt", 2,
                BigDecimal.ONE, null, null, null, false);
        assertFalse(stoppedInInactive.available());
        assertThrows(BusinessException.class, () -> fixture.service.startSelling(stoppedInInactive.id()));

        Food available = fixture.service.create("Đang bán", 1, BigDecimal.ONE, null, null, null, true);
        assertThrows(BusinessException.class, () -> fixture.service.update(available.id(), available.name(), 2,
                available.price(), available.description(), available.imagePath(), null, false));
        assertEquals(1, fixture.service.findById(available.id()).orElseThrow().categoryId());

        Food stopped = fixture.service.stopSelling(available.id());
        Food moved = fixture.service.update(stopped.id(), stopped.name(), 2, stopped.price(),
                stopped.description(), stopped.imagePath(), null, false);
        assertEquals(2, moved.categoryId());
        assertFalse(moved.available());

        assertTrue(fixture.service.hasOrderDetails(7));
        assertThrows(BusinessException.class, () -> fixture.service.delete(7));
        assertFalse(fixture.service.hasOrderDetails(available.id()));
        fixture.service.delete(available.id());
        assertTrue(fixture.service.findById(available.id()).isEmpty());
    }

    @Test
    void onlyCurrentActiveAdminCanUseManagementOperationsAndLockErrorsAreActionable() throws Exception {
        Fixture fixture = new Fixture();
        assertThrows(SecurityException.class, fixture.service::findAll);

        fixture.sessions.start(new UserSession(2, "staff", "Nhân viên demo", RoleCode.STAFF));
        assertDoesNotThrow(fixture.service::findAvailable,
                "The read-only active menu is available for future staff ordering use cases");
        assertThrows(SecurityException.class, fixture.service::findAll);
        assertThrows(SecurityException.class, () -> fixture.service.create("Staff", 1,
                BigDecimal.ONE, null, null, null, false));

        fixture.sessions.end();
        fixture.admin();
        fixture.foods.createFailure = new SQLException("lock timeout", "HY000", 1205);
        BusinessException retry = assertThrows(BusinessException.class, () -> fixture.service.create("Thử lock", 1,
                BigDecimal.ONE, null, null, null, false));
        assertEquals("Dữ liệu đang được cập nhật đồng thời. Vui lòng thử lại.", retry.getMessage());

        fixture.foods.deleteFailure = new SQLException("foreign key reference race", "23000", 1451);
        BusinessException referenced = assertThrows(BusinessException.class, () -> fixture.service.delete(7));
        assertTrue(referenced.getMessage().contains("chi tiết đơn hàng"));

        fixture.accounts.add(4, 1, "second_admin", "Admin@123", "Quản trị khác", true);
        fixture.accounts.setActive(1, false, 4);
        assertThrows(SecurityException.class, fixture.service::findAll);
        assertTrue(fixture.sessions.current().isEmpty());
    }

    private static final class Fixture {
        final PasswordHasher passwords = new PasswordHasher();
        final AuthenticationServiceTest.MemoryAccounts accounts = new AuthenticationServiceTest.MemoryAccounts(passwords);
        final SessionManager sessions = new SessionManager();
        final MemoryCategories categories = new MemoryCategories();
        final MemoryPromotions promotions = new MemoryPromotions();
        final MemoryFoods foods = new MemoryFoods(categories);
        final FoodService service = new FoodService(foods, categories, promotions, accounts, sessions);

        void admin() {
            sessions.start(new UserSession(1, "admin", "Quản trị demo", RoleCode.ADMIN));
        }
    }

    private static final class MemoryCategories implements CategoryRepository {
        private final Map<Long, Category> rows = new LinkedHashMap<>();
        private long nextId = 3;

        MemoryCategories() {
            rows.put(1L, new Category(1, "Đang hoạt động", null, true, LocalDateTime.now()));
            rows.put(2L, new Category(2, "Ngừng sử dụng", null, false, LocalDateTime.now()));
        }

        @Override public List<Category> findAll() { return List.copyOf(rows.values()); }
        @Override public List<Category> findActive() { return rows.values().stream().filter(Category::active).toList(); }
        @Override public Optional<Category> findById(long id) { return Optional.ofNullable(rows.get(id)); }
        @Override public List<Category> search(String name, Boolean active) {
            return rows.values().stream()
                    .filter(row -> name == null || row.name().toLowerCase().contains(name.toLowerCase()))
                    .filter(row -> active == null || row.active() == active).toList();
        }
        @Override public boolean nameExists(String name, Long exceptId) {
            return rows.values().stream().anyMatch(row -> !java.util.Objects.equals(row.id(), exceptId)
                    && row.name().equalsIgnoreCase(name));
        }
        @Override public long create(String name, String description) {
            long id = nextId++;
            rows.put(id, new Category(id, name, description, true, LocalDateTime.now()));
            return id;
        }
        @Override public boolean update(long id, String name, String description) {
            Category old = rows.get(id);
            if (old == null) return false;
            rows.put(id, new Category(id, name, description, old.active(), old.createdAt()));
            return true;
        }
        @Override public boolean setActive(long id, boolean active) {
            Category old = rows.get(id);
            if (old == null) return false;
            rows.put(id, new Category(id, old.name(), old.description(), active, old.createdAt()));
            return true;
        }
        @Override public boolean hasFoods(long id) { return false; }
        @Override public boolean hasAvailableFoods(long id) { return false; }
        @Override public CategoryDeactivationResult deactivateIfNoAvailableFoods(long id) {
            return setActive(id, false) ? CategoryDeactivationResult.DEACTIVATED : CategoryDeactivationResult.NOT_FOUND;
        }
        @Override public boolean delete(long id) { return rows.remove(id) != null; }
    }

    private static final class MemoryPromotions implements PromotionRepository {
        private final Map<Long, Promotion> rows = new LinkedHashMap<>();
        private final Set<Long> usable = ConcurrentHashMap.newKeySet();

        MemoryPromotions() {
            rows.put(10L, new Promotion(10, "Khuyến mại hợp lệ", new BigDecimal("10.00"),
                    LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1), true));
            rows.put(11L, new Promotion(11, "Khuyến mại hết hạn", new BigDecimal("5.00"),
                    LocalDateTime.now().minusDays(2), LocalDateTime.now().minusDays(1), false));
            usable.add(10L);
        }

        void expire(long id) { usable.remove(id); }
        @Override public List<Promotion> findAll() { return List.copyOf(rows.values()); }
        @Override public List<Promotion> findUsableNow() {
            return usable.stream().map(rows::get).filter(java.util.Objects::nonNull).toList();
        }
        @Override public Optional<Promotion> findById(long id) { return Optional.ofNullable(rows.get(id)); }
        @Override public boolean isUsableNow(long id) { return usable.contains(id); }
        @Override public boolean nameExists(String name, Long exceptId) {
            return rows.values().stream().anyMatch(row -> !java.util.Objects.equals(row.id(), exceptId)
                    && row.name().equalsIgnoreCase(name));
        }
        @Override public long create(String name, BigDecimal discountPercent, LocalDateTime startsAt,
                                     LocalDateTime endsAt, boolean active) {
            long id = rows.keySet().stream().mapToLong(Long::longValue).max().orElse(0) + 1;
            rows.put(id, new Promotion(id, name, discountPercent, startsAt, endsAt, active));
            return id;
        }
        @Override public boolean update(long id, String name, BigDecimal discountPercent, LocalDateTime startsAt,
                                        LocalDateTime endsAt, boolean active) {
            if (!rows.containsKey(id)) return false;
            rows.put(id, new Promotion(id, name, discountPercent, startsAt, endsAt, active));
            return true;
        }
        @Override public boolean setActive(long id, boolean active) {
            Promotion old = rows.get(id);
            if (old == null) return false;
            rows.put(id, new Promotion(id, old.name(), old.discountPercent(), old.startsAt(), old.endsAt(), active));
            if (active) usable.add(id); else usable.remove(id);
            return true;
        }
        @Override public boolean hasFoods(long id) { return false; }
        @Override public com.foodmanagement.dao.PromotionDeleteResult deleteIfUnreferenced(long id) {
            return rows.remove(id) == null ? com.foodmanagement.dao.PromotionDeleteResult.NOT_FOUND
                    : com.foodmanagement.dao.PromotionDeleteResult.DELETED;
        }
    }

    private static final class MemoryFoods implements FoodRepository {
        private final Map<Long, Food> rows = new LinkedHashMap<>();
        private final Set<Long> references = ConcurrentHashMap.newKeySet();
        private final MemoryCategories categories;
        private long nextId = 1;
        private SQLException createFailure;
        private SQLException deleteFailure;

        MemoryFoods(MemoryCategories categories) {
            this.categories = categories;
            rows.put(7L, new Food(7, 1, null, "Có lịch sử", null, BigDecimal.ONE, null, false, LocalDateTime.now()));
            references.add(7L);
        }

        @Override public List<Food> findAll() { return List.copyOf(rows.values()); }
        @Override public List<Food> findAvailable() {
            return rows.values().stream().filter(Food::available)
                    .filter(food -> categories.findById(food.categoryId()).map(Category::active).orElse(false)).toList();
        }
        @Override public SalesMenuSnapshot findAvailableForSalesSnapshot() {
            List<SalesMenuSnapshot.Entry> entries = findAvailable().stream()
                    .map(food -> new SalesMenuSnapshot.Entry(food, null, null)).toList();
            return new SalesMenuSnapshot(entries, LocalDateTime.of(2026, 12, 1, 10, 30));
        }
        @Override public Optional<Food> findById(long id) { return Optional.ofNullable(rows.get(id)); }
        @Override public List<Food> search(String name, Long categoryId, Boolean available) {
            return rows.values().stream()
                    .filter(food -> name == null || food.name().toLowerCase().contains(name.toLowerCase()))
                    .filter(food -> categoryId == null || food.categoryId() == categoryId)
                    .filter(food -> available == null || food.available() == available).toList();
        }
        @Override public boolean nameExists(String name, Long exceptId) {
            return rows.values().stream().anyMatch(food -> !java.util.Objects.equals(food.id(), exceptId)
                    && food.name().equalsIgnoreCase(name));
        }
        @Override public Food create(String name, long categoryId, Long promotionId, BigDecimal price,
                                     String description, String imagePath, boolean available) throws SQLException {
            if (createFailure != null) throw createFailure;
            Category category = categories.findById(categoryId).orElseThrow(
                    () -> new FoodPersistenceException(FoodPersistenceException.Reason.CATEGORY_NOT_FOUND));
            if (available && !category.active()) throw new FoodPersistenceException(FoodPersistenceException.Reason.CATEGORY_INACTIVE);
            Food created = new Food(nextId++, categoryId, promotionId, name, description, price, imagePath,
                    available, LocalDateTime.now());
            rows.put(created.id(), created);
            return created;
        }
        @Override public Food update(long id, String name, long categoryId, Long promotionId, BigDecimal price,
                                     String description, String imagePath, boolean available) throws SQLException {
            Food old = rows.get(id);
            if (old == null) throw new FoodPersistenceException(FoodPersistenceException.Reason.FOOD_NOT_FOUND);
            Category target = categories.findById(categoryId).orElseThrow(
                    () -> new FoodPersistenceException(FoodPersistenceException.Reason.CATEGORY_NOT_FOUND));
            if (!target.active() && (available || old.available() && old.categoryId() != categoryId)) {
                throw new FoodPersistenceException(FoodPersistenceException.Reason.CATEGORY_INACTIVE);
            }
            Food updated = new Food(id, categoryId, promotionId, name, description, price, imagePath,
                    available, old.createdAt());
            rows.put(id, updated);
            return updated;
        }
        @Override public Food setAvailable(long id, boolean available) throws SQLException {
            Food old = rows.get(id);
            if (old == null) throw new FoodPersistenceException(FoodPersistenceException.Reason.FOOD_NOT_FOUND);
            if (available && !categories.findById(old.categoryId()).orElseThrow().active()) {
                throw new FoodPersistenceException(FoodPersistenceException.Reason.CATEGORY_INACTIVE);
            }
            Food updated = new Food(id, old.categoryId(), old.promotionId(), old.name(), old.description(),
                    old.price(), old.imagePath(), available, old.createdAt());
            rows.put(id, updated);
            return updated;
        }
        @Override public boolean hasOrderDetails(long id) { return references.contains(id); }
        @Override public void delete(long id) throws SQLException {
            if (deleteFailure != null) throw deleteFailure;
            if (references.contains(id)) throw new FoodPersistenceException(FoodPersistenceException.Reason.ORDER_REFERENCED);
            if (rows.remove(id) == null) throw new FoodPersistenceException(FoodPersistenceException.Reason.FOOD_NOT_FOUND);
        }
    }
}
