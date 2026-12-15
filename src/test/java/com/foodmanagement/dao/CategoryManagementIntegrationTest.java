package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.model.Category;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.service.AuthenticationService;
import com.foodmanagement.service.BusinessException;
import com.foodmanagement.service.CategoryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CategoryManagementIntegrationTest {
    private static final String CATEGORY_PREFIX = "testday4cat_";
    private static final String FOOD_PREFIX = "testday4food_";

    private final CategoryDao categoryDao = new CategoryDao();
    private final UserAccountDao accountDao = new UserAccountDao();
    private String marker;
    private SessionManager sessions;
    private CategoryService service;

    @BeforeEach
    void configureIntegrationTest() throws Exception {
        Assumptions.assumeTrue(Boolean.getBoolean("foodmanagement.integrationTest")
                        && com.foodmanagement.config.TestDatabaseSettings.isConfigured(),
                "NOT TESTED: enable integration tests and configure local database.properties");
        marker = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        sessions = new SessionManager();
        service = new CategoryService(categoryDao, accountDao, sessions);
    }

    @AfterEach
    void removeOnlyRowsMarkedByThisTest() throws SQLException {
        if (marker == null) return;
        String foodNamePrefix = FOOD_PREFIX + marker + "_";
        String categoryNamePrefix = CATEGORY_PREFIX + marker + "_";
        try (Connection connection = DatabaseConnection.open()) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "DELETE FROM foods WHERE LEFT(name, CHAR_LENGTH(?)) = ?")) {
                statement.setString(1, foodNamePrefix);
                statement.setString(2, foodNamePrefix);
                statement.executeUpdate();
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "DELETE FROM categories WHERE LEFT(name, CHAR_LENGTH(?)) = ? "
                            + "AND NOT EXISTS (SELECT 1 FROM foods WHERE foods.category_id = categories.id)")) {
                statement.setString(1, categoryNamePrefix);
                statement.setString(2, categoryNamePrefix);
                statement.executeUpdate();
            }
        }
    }

    @Test
    void adminCrudSearchFiltersAndEnforcesSchemaLimitsAgainstMySql() throws Exception {
        new AuthenticationService(accountDao, sessions, new PasswordHasher()).login("admin", "Demo@123");
        String alphaName = categoryName("alpha");
        String betaName = categoryName("beta");

        Category alpha = service.create("  " + alphaName + "  ", "  Mô tả kiểm thử  ");
        Category beta = service.create(betaName, null);
        assertEquals(alphaName, alpha.name());
        assertEquals("Mô tả kiểm thử", alpha.description());
        assertEquals(alpha, service.findById(alpha.id()).orElseThrow());
        assertTrue(service.findAll().stream().anyMatch(row -> row.id() == alpha.id()));
        assertTrue(service.findActive().stream().anyMatch(row -> row.id() == alpha.id()));
        assertTrue(service.findById(Long.MAX_VALUE).isEmpty());

        assertThrows(BusinessException.class, () -> service.create("   ", null));
        assertThrows(BusinessException.class, () -> service.create("x".repeat(81), null));
        assertThrows(BusinessException.class, () -> service.create(categoryName("description-limit"), "x".repeat(256)));
        assertThrows(BusinessException.class, () -> service.create(alphaName.toUpperCase(), null),
                "The configured ai_ci collation treats case variants as equal");

        service.update(alpha.id(), alphaName, "Updated description");
        assertEquals("Updated description", service.findById(alpha.id()).orElseThrow().description());
        assertThrows(BusinessException.class, () -> service.update(beta.id(), alphaName, null));
        assertTrue(service.search(marker, true).stream().anyMatch(row -> row.id() == alpha.id()));
        assertTrue(service.search(alphaName, false).isEmpty());

        service.deactivate(alpha.id());
        assertFalse(service.findById(alpha.id()).orElseThrow().active());
        assertTrue(service.findAll().stream().anyMatch(row -> row.id() == alpha.id() && !row.active()));
        assertTrue(service.search(marker, false).stream().anyMatch(row -> row.id() == alpha.id()));
        service.activate(alpha.id());
        assertTrue(service.search(alphaName, true).stream().anyMatch(row -> row.id() == alpha.id()));

        assertFalse(service.hasFoods(beta.id()));
        service.delete(beta.id());
        assertTrue(service.findById(beta.id()).isEmpty());
        assertThrows(BusinessException.class, () -> service.deactivate(Long.MAX_VALUE));
    }

    @Test
    void deactivationDependsOnAvailableFoodsAndNeverChangesFoodState() throws Exception {
        new AuthenticationService(accountDao, sessions, new PasswordHasher()).login("admin", "Demo@123");
        Category stoppedOnly = service.create(categoryName("stopped-only"), null);
        insertFood(stoppedOnly, false, "stopped-only");
        assertTrue(service.hasFoods(stoppedOnly.id()));
        assertFalse(service.hasAvailableFoods(stoppedOnly.id()));
        service.deactivate(stoppedOnly.id());
        assertFalse(service.findById(stoppedOnly.id()).orElseThrow().active());
        BusinessException referenced = assertThrows(BusinessException.class, () -> service.delete(stoppedOnly.id()));
        assertTrue(referenced.getMessage().contains("đang được món ăn sử dụng"));
        SQLException foreignKey = assertThrows(SQLException.class, () -> categoryDao.delete(stoppedOnly.id()));
        assertEquals(1451, foreignKey.getErrorCode());
        assertEquals(java.util.List.of(false), foodAvailability(stoppedOnly.id()));

        Category activeOnly = service.create(categoryName("active-only"), null);
        insertFood(activeOnly, true, "active-only");
        assertTrue(service.hasAvailableFoods(activeOnly.id()));
        assertCannotDeactivateWithAvailableFood(activeOnly);
        assertEquals(java.util.List.of(true), foodAvailability(activeOnly.id()));

        Category mixed = service.create(categoryName("mixed"), null);
        insertFood(mixed, true, "mixed-active");
        insertFood(mixed, false, "mixed-stopped");
        assertTrue(service.hasAvailableFoods(mixed.id()));
        assertCannotDeactivateWithAvailableFood(mixed);
        assertEquals(java.util.List.of(true, false), foodAvailability(mixed.id()));
    }

    @Test
    void staffAndUnauthenticatedSessionsAreRejectedByService() throws Exception {
        assertThrows(SecurityException.class, service::findAll);
        new AuthenticationService(accountDao, sessions, new PasswordHasher()).login("nhanvien1", "Demo@123");
        assertThrows(SecurityException.class, service::findActive);
        assertThrows(SecurityException.class, () -> service.create(categoryName("forbidden"), null));
        assertThrows(SecurityException.class, () -> service.deactivate(1));
    }

    private String categoryName(String suffix) {
        return CATEGORY_PREFIX + marker + "_" + suffix;
    }

    private void insertFood(Category category, boolean available, String suffix) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO foods(category_id, name, price, is_available) VALUES(?, ?, 1.00, ?)")) {
            statement.setLong(1, category.id());
            statement.setString(2, FOOD_PREFIX + marker + "_" + suffix);
            statement.setBoolean(3, available);
            statement.executeUpdate();
        }
    }

    private java.util.List<Boolean> foodAvailability(long categoryId) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT is_available FROM foods WHERE category_id = ? AND name LIKE ? ORDER BY name")) {
            statement.setLong(1, categoryId);
            statement.setString(2, FOOD_PREFIX + marker + "_%");
            try (var result = statement.executeQuery()) {
                java.util.List<Boolean> availability = new java.util.ArrayList<>();
                while (result.next()) availability.add(result.getBoolean(1));
                return java.util.List.copyOf(availability);
            }
        }
    }

    private void assertCannotDeactivateWithAvailableFood(Category category) throws Exception {
        BusinessException blocked = assertThrows(BusinessException.class, () -> service.deactivate(category.id()));
        assertEquals("Không thể ngừng sử dụng danh mục vì vẫn còn món ăn đang bán. "
                + "Vui lòng ngừng bán hoặc chuyển danh mục của các món ăn trước.", blocked.getMessage());
        assertTrue(service.findById(category.id()).orElseThrow().active(),
                "Category must remain active when deactivation is refused");
        assertTrue(service.hasAvailableFoods(category.id()));
    }
}
