package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.model.Category;
import com.foodmanagement.model.Food;
import com.foodmanagement.model.Promotion;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.service.AuthenticationService;
import com.foodmanagement.service.BusinessException;
import com.foodmanagement.service.FoodService;
import com.foodmanagement.service.PromotionService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PromotionManagementIntegrationTest {
    private final PromotionDao promotionDao = new PromotionDao();
    private final FoodDao foodDao = new FoodDao();
    private final CategoryDao categoryDao = new CategoryDao();
    private final UserAccountDao accountDao = new UserAccountDao();
    private final List<Long> promotionIds = new ArrayList<>();
    private final List<Long> foodIds = new ArrayList<>();
    private final List<Long> categoryIds = new ArrayList<>();
    private String marker;
    private SessionManager sessions;
    private PromotionService promotions;
    private FoodService foods;

    @BeforeEach
    void loginAsAdminWithAnIsolatedFixtureMarker() throws Exception {
        Assumptions.assumeTrue(Boolean.getBoolean("foodmanagement.integrationTest")
                        && com.foodmanagement.config.TestDatabaseSettings.isConfigured(),
                "NOT TESTED: enable integration tests and configure local database.properties");
        marker = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        promotionIds.clear();
        foodIds.clear();
        categoryIds.clear();
        sessions = new SessionManager();
        new AuthenticationService(accountDao, sessions, new PasswordHasher()).login("admin", "Demo@123");
        promotions = new PromotionService(promotionDao, accountDao, sessions);
        foods = new FoodService(foodDao, categoryDao, promotionDao, accountDao, sessions);
    }

    @AfterEach
    void removeOnlyRowsCreatedByThisTest() throws SQLException {
        if (marker == null) return;
        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try {
                for (long id : foodIds) deleteById(connection, "DELETE FROM foods WHERE id = ?", id);
                for (long id : promotionIds) deleteById(connection, "DELETE FROM promotions WHERE id = ?", id);
                for (long id : categoryIds) deleteById(connection, "DELETE FROM categories WHERE id = ?", id);
                connection.commit();
            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    exception.addSuppressed(rollbackFailure);
                }
                throw exception;
            }
        }
    }

    @Test
    void adminCanCrudPromotionsAndMysqlEnforcesDuplicateNames() throws Exception {
        LocalDateTime now = LocalDateTime.now().withNano(0);
        Promotion created = createPromotion("crud", new BigDecimal("12.50"),
                now.plusDays(2), now.plusDays(3), false);
        assertEquals(new BigDecimal("12.50"), created.discountPercent());
        assertEquals(now.plusDays(2), promotionDao.findById(created.id()).orElseThrow().startsAt());
        assertTrue(promotions.findAll().stream().anyMatch(row -> row.id() == created.id()));
        assertEquals(created, promotions.findById(created.id()).orElseThrow());

        assertThrows(BusinessException.class, () -> createPromotion("duplicate", BigDecimal.ONE,
                now, now.plusDays(1), true, created.name()));
        SQLException uniqueViolation = assertThrows(SQLException.class,
                () -> promotionDao.create(created.name(), BigDecimal.ONE, now, now.plusDays(1), true));
        assertEquals(1062, uniqueViolation.getErrorCode());
        assertDoesNotThrow(() -> promotions.update(created.id(), created.name(), new BigDecimal("100.00"),
                now.plusDays(1), now.plusDays(4), true));
        assertEquals(new BigDecimal("100.00"), promotionDao.findById(created.id()).orElseThrow().discountPercent());
        assertTrue(promotionDao.findById(created.id()).orElseThrow().active());

        promotions.setActive(created.id(), false);
        assertFalse(promotionDao.findById(created.id()).orElseThrow().active());
        promotions.setActive(created.id(), true);
        assertTrue(promotionDao.findById(created.id()).orElseThrow().active());
        promotions.delete(created.id());
        promotionIds.remove(created.id());
        assertTrue(promotionDao.findById(created.id()).isEmpty());
        assertThrows(BusinessException.class, () -> promotions.delete(created.id()));
    }

    @Test
    void mysqlCurrentTimestampSelectsOnlyActivePromotionsInsideTheWindow() throws Exception {
        LocalDateTime now = LocalDateTime.now().withNano(0);
        Promotion future = createPromotion("future", BigDecimal.ONE, now.plusMinutes(2), now.plusHours(1), true);
        Promotion current = createPromotion("current", BigDecimal.ONE, now.minusMinutes(2), now.plusMinutes(2), true);
        Promotion expired = createPromotion("expired", BigDecimal.ONE, now.minusHours(2), now.minusMinutes(2), true);
        Promotion inactive = createPromotion("inactive", BigDecimal.ONE, now.minusMinutes(2), now.plusMinutes(2), false);

        List<Long> usableIds = promotionDao.findUsableNow().stream().map(Promotion::id).toList();
        assertTrue(usableIds.contains(current.id()));
        assertFalse(usableIds.contains(future.id()));
        assertFalse(usableIds.contains(expired.id()));
        assertFalse(usableIds.contains(inactive.id()));
        assertTrue(promotionDao.isUsableNow(current.id()));
        assertFalse(promotionDao.isUsableNow(expired.id()));
    }

    @Test
    void deactivationKeepsFoodReferenceAndDoesNotRemoveFoodFromTheSellableMenu() throws Exception {
        LocalDateTime now = LocalDateTime.now().withNano(0);
        Promotion promotion = createPromotion("assigned", new BigDecimal("15.00"),
                now.minusDays(1), now.plusDays(1), true);
        Category category = createCategory();
        Food food = foods.create(foodName(), category.id(), new BigDecimal("45000.00"),
                null, null, promotion.id(), true);
        foodIds.add(food.id());
        assertTrue(promotionDao.hasFoods(promotion.id()));

        assertThrows(BusinessException.class, () -> promotions.delete(promotion.id()));
        promotions.setActive(promotion.id(), false);
        assertTrue(promotionDao.hasFoods(promotion.id()), "Deactivation must preserve the promotion_id link");
        assertFalse(promotionDao.findById(promotion.id()).orElseThrow().active());
        assertTrue(foods.findAvailable().stream().anyMatch(item -> item.id() == food.id()),
                "Promotion inactivity must not stop an otherwise available food");

        Food edited = foods.update(food.id(), food.name(), category.id(), food.price(),
                "Mô tả cập nhật", null, promotion.id(), true);
        assertEquals(promotion.id(), edited.promotionId(),
                "Unrelated food edits may retain the old inactive promotion link");
        assertThrows(BusinessException.class, () -> foods.create(foodName() + "_other", category.id(),
                BigDecimal.ONE, null, null, promotion.id(), true),
                "A new food assignment must reject an inactive promotion");

        foodDao.delete(food.id());
        foodIds.remove(food.id());
        promotions.delete(promotion.id());
        promotionIds.remove(promotion.id());
    }

    @Test
    void futureAndExpiredPromotionLinksCanBeRetainedButCannotBeAssignedToNewFood() throws Exception {
        LocalDateTime now = LocalDateTime.now().withNano(0);
        Promotion future = createPromotion("future-assign", BigDecimal.ONE, now.plusDays(1), now.plusDays(2), true);
        Promotion expiring = createPromotion("expired-assign", BigDecimal.ONE,
                now.minusDays(2), now.plusDays(1), true);
        Category category = createCategory();

        assertThrows(BusinessException.class, () -> foods.create(foodName(), category.id(), BigDecimal.ONE,
                null, null, future.id(), true));
        Food legacyFood = foods.create(foodName(), category.id(), BigDecimal.ONE,
                null, null, expiring.id(), false);
        foodIds.add(legacyFood.id());
        promotions.update(expiring.id(), expiring.name(), expiring.discountPercent(),
                now.minusDays(3), now.minusDays(1), true);
        assertThrows(BusinessException.class, () -> foods.create(foodName() + "_expired", category.id(), BigDecimal.ONE,
                null, null, expiring.id(), true));

        Food edited = foods.update(legacyFood.id(), legacyFood.name(), category.id(), BigDecimal.ONE,
                "Giữ liên kết cũ", null, expiring.id(), false);
        assertEquals(expiring.id(), edited.promotionId());
    }

    private Promotion createPromotion(String suffix, BigDecimal discount, LocalDateTime startsAt,
                                      LocalDateTime endsAt, boolean active) throws SQLException {
        return createPromotion(suffix, discount, startsAt, endsAt, active, null);
    }

    private Promotion createPromotion(String suffix, BigDecimal discount, LocalDateTime startsAt,
                                      LocalDateTime endsAt, boolean active, String explicitName) throws SQLException {
        String name = explicitName == null ? "testday6promo_" + marker + "_" + suffix : explicitName;
        Promotion created = promotions.create(name, discount, startsAt, endsAt, active);
        promotionIds.add(created.id());
        return created;
    }

    private Category createCategory() throws SQLException {
        long id = categoryDao.create("testday6promocat_" + marker, "Fixture promotion integration");
        categoryIds.add(id);
        return categoryDao.findById(id).orElseThrow();
    }

    private String foodName() {
        return "testday6promofood_" + marker + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 6);
    }

    private static void deleteById(Connection connection, String sql, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.executeUpdate();
        }
    }
}
