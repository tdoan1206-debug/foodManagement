package com.foodmanagement.ai;

import com.foodmanagement.dao.*;
import com.foodmanagement.model.*;
import com.foodmanagement.security.*;
import com.foodmanagement.service.CategoryService;
import com.foodmanagement.service.FoodService;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.*;

final class RecommendationFixtures {
    static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 16, 10, 0);

    final SessionManager sessions = new SessionManager();
    final Accounts accounts = new Accounts();
    final Categories categories = new Categories();
    final Promotions promotions = new Promotions();
    final Foods foods = new Foods(categories, promotions);
    final FoodService foodService = new FoodService(foods, categories, promotions, accounts, sessions);
    final CategoryService categoryService = new CategoryService(categories, accounts, sessions);

    RecommendationFixtures() {
        sessions.start(new UserSession(1, "admin", "Admin", RoleCode.ADMIN));
        categories.rows.put(1L, new Category(1, "Đồ ăn", null, true, NOW));
        categories.rows.put(2L, new Category(2, "Đồ uống", null, true, NOW));
        categories.rows.put(3L, new Category(3, "Ngừng hoạt động", null, false, NOW));
        Promotion promotion = new Promotion(9, "Giảm 10%", new BigDecimal("10.00"), NOW.minusDays(1), NOW.plusDays(1), true);
        promotions.rows.put(promotion.id(), promotion);
        foods.rows.put(11L, food(11, 1, "Phở", "Món nước", "50000.00", true, 9L));
        foods.rows.put(12L, food(12, 2, "Trà đào", "Thức uống", "20000.00", true, null));
        foods.rows.put(13L, food(13, 3, "Món danh mục tắt", null, "1000.00", true, null));
        foods.rows.put(14L, food(14, 1, "Món ngừng bán", null, "1000.00", false, null));
    }

    static Food food(long id, long category, String name, String description, String price,
                     boolean available, Long promotionId) {
        return new Food(id, category, promotionId, name, description, new BigDecimal(price), null, available, NOW);
    }

    void loginStaff() {
        sessions.end();
        sessions.start(new UserSession(2, "staff", "Staff", RoleCode.STAFF));
    }

    static final class Accounts implements AccountRepository {
        volatile boolean active = true;
        volatile String role = "ADMIN";

        private UserAccountDetails details(long id) {
            if (id != 1 && id != 2) return null;
            String code = id == 1 ? role : "STAFF";
            return new UserAccountDetails(new UserAccount(id, code.equals("ADMIN") ? 1 : 2,
                    id == 1 ? "admin" : "staff", "not-for-prompt", "Name", active, NOW),
                    new Role(code.equals("ADMIN") ? 1 : 2, code, code));
        }

        @Override public Optional<UserAccountDetails> findByUsername(String username) { return Optional.empty(); }
        @Override public Optional<UserAccountDetails> findById(long id) { return Optional.ofNullable(details(id)); }
        @Override public List<AccountSummary> search(String text, String roleCode, Boolean active) { return List.of(); }
        @Override public List<Role> findRoles() { return List.of(); }
        @Override public boolean usernameExists(String username, Long exceptId) { return false; }
        @Override public void create(String username, String passwordHash, String fullName, long roleId) { throw new UnsupportedOperationException(); }
        @Override public void updateProfile(long id, String fullName, long roleId, long actorId) { throw new UnsupportedOperationException(); }
        @Override public boolean replacePassword(long id, String expectedHash, String newHash) { throw new UnsupportedOperationException(); }
        @Override public void resetPassword(long id, String passwordHash) { throw new UnsupportedOperationException(); }
        @Override public boolean setActive(long id, boolean active, long actorId) { this.active = active; return true; }
    }

    static final class Categories implements CategoryRepository {
        final Map<Long, Category> rows = new LinkedHashMap<>();
        @Override public List<Category> findAll() { return List.copyOf(rows.values()); }
        @Override public List<Category> findActive() { return rows.values().stream().filter(Category::active).toList(); }
        @Override public Optional<Category> findById(long id) { return Optional.ofNullable(rows.get(id)); }
        @Override public List<Category> search(String name, Boolean active) { return findAll(); }
        @Override public boolean nameExists(String name, Long exceptId) { return false; }
        @Override public long create(String name, String description) { throw new UnsupportedOperationException(); }
        @Override public boolean update(long id, String name, String description) { throw new UnsupportedOperationException(); }
        @Override public boolean setActive(long id, boolean active) {
            Category old = rows.get(id); if (old == null) return false;
            rows.put(id, new Category(id, old.name(), old.description(), active, old.createdAt())); return true;
        }
        @Override public boolean hasFoods(long id) { return false; }
        @Override public boolean hasAvailableFoods(long id) { return false; }
        @Override public CategoryDeactivationResult deactivateIfNoAvailableFoods(long id) { throw new UnsupportedOperationException(); }
        @Override public boolean delete(long id) { throw new UnsupportedOperationException(); }
    }

    static final class Promotions implements PromotionRepository {
        final Map<Long, Promotion> rows = new LinkedHashMap<>();
        @Override public List<Promotion> findAll() { return List.copyOf(rows.values()); }
        @Override public List<Promotion> findUsableNow() { return findAll(); }
        @Override public Optional<Promotion> findById(long id) { return Optional.ofNullable(rows.get(id)); }
        @Override public boolean isUsableNow(long id) { return findById(id).map(row -> row.isUsableAt(NOW)).orElse(false); }
        @Override public boolean nameExists(String name, Long exceptId) { return false; }
        @Override public long create(String name, BigDecimal percent, LocalDateTime starts, LocalDateTime ends, boolean active) { throw new UnsupportedOperationException(); }
        @Override public boolean update(long id, String name, BigDecimal percent, LocalDateTime starts, LocalDateTime ends, boolean active) { throw new UnsupportedOperationException(); }
        @Override public boolean setActive(long id, boolean active) { throw new UnsupportedOperationException(); }
        @Override public boolean hasFoods(long id) { return false; }
        @Override public PromotionDeleteResult deleteIfUnreferenced(long id) { throw new UnsupportedOperationException(); }
    }

    static final class Foods implements FoodRepository {
        final Map<Long, Food> rows = new LinkedHashMap<>();
        final Categories categories;
        final Promotions promotions;
        volatile String lastReadThread;
        volatile SQLException readFailure;
        volatile int reads;
        Foods(Categories categories, Promotions promotions) { this.categories = categories; this.promotions = promotions; }
        @Override public List<Food> findAll() { return List.copyOf(rows.values()); }
        @Override public List<Food> findAvailable() {
            return rows.values().stream().filter(Food::available)
                    .filter(food -> categories.rows.get(food.categoryId()) != null
                            && categories.rows.get(food.categoryId()).active()).toList();
        }
        @Override public SalesMenuSnapshot findAvailableForSalesSnapshot() throws SQLException {
            lastReadThread = Thread.currentThread().getName();
            reads++;
            if (readFailure != null) throw readFailure;
            var rows = findAvailable().stream().map(food -> {
                Promotion promotion = food.promotionId() == null ? null : promotions.rows.get(food.promotionId());
                return new SalesMenuSnapshot.Entry(food, food.promotionId(), promotion);
            }).toList();
            return new SalesMenuSnapshot(rows, NOW);
        }
        @Override public Optional<Food> findById(long id) { return Optional.ofNullable(rows.get(id)); }
        @Override public List<Food> search(String name, Long categoryId, Boolean available) { return findAvailable(); }
        @Override public boolean nameExists(String name, Long exceptId) { return false; }
        @Override public Food create(String name, long categoryId, Long promotionId, BigDecimal price, String description, String imagePath, boolean available) { throw new UnsupportedOperationException(); }
        @Override public Food update(long id, String name, long categoryId, Long promotionId, BigDecimal price, String description, String imagePath, boolean available) { throw new UnsupportedOperationException(); }
        @Override public Food setAvailable(long id, boolean available) {
            Food old = rows.get(id); if (old == null) return null;
            Food changed = new Food(old.id(), old.categoryId(), old.promotionId(), old.name(), old.description(),
                    old.price(), old.imagePath(), available, old.createdAt()); rows.put(id, changed); return changed;
        }
        @Override public boolean hasOrderDetails(long id) { return false; }
        @Override public void delete(long id) { throw new UnsupportedOperationException(); }
    }
}
