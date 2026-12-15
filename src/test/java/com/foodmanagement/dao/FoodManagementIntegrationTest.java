package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.model.Category;
import com.foodmanagement.model.Food;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.service.AuthenticationService;
import com.foodmanagement.service.BusinessException;
import com.foodmanagement.service.CategoryService;
import com.foodmanagement.service.FoodService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.*;

class FoodManagementIntegrationTest {
    private static final String FOOD_PREFIX = "testday4food_";
    private static final String CATEGORY_PREFIX = "testday4foodcat_";
    private static final String PROMOTION_PREFIX = "testday4promotion_";

    private final FoodDao foodDao = new FoodDao();
    private final CategoryDao categoryDao = new CategoryDao();
    private final PromotionDao promotionDao = new PromotionDao();
    private final UserAccountDao accountDao = new UserAccountDao();
    private final List<Long> testOrderIds = new ArrayList<>();
    private String marker;
    private SessionManager sessions;
    private FoodService service;
    private CategoryService categoryService;

    @BeforeEach
    void configureIntegrationTest() throws Exception {
        Assumptions.assumeTrue(Boolean.getBoolean("foodmanagement.integrationTest")
                        && com.foodmanagement.config.TestDatabaseSettings.isConfigured(),
                "NOT TESTED: enable integration tests and configure local database.properties");
        marker = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        testOrderIds.clear();
        sessions = new SessionManager();
        new AuthenticationService(accountDao, sessions, new PasswordHasher()).login("admin", "Demo@123");
        service = new FoodService(foodDao, categoryDao, promotionDao, accountDao, sessions);
        categoryService = new CategoryService(categoryDao, accountDao, sessions);
    }

    @AfterEach
    void removeOnlyRowsMarkedByThisTest() throws SQLException {
        if (marker == null) return;
        String foodPrefix = FOOD_PREFIX + marker + "_";
        String categoryPrefix = CATEGORY_PREFIX + marker + "_";
        String promotionPrefix = PROMOTION_PREFIX + marker + "_";
        try (Connection connection = DatabaseConnection.open()) {
            boolean originalAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement statement = connection.prepareStatement(
                        "DELETE FROM order_details WHERE food_id IN "
                                + "(SELECT id FROM foods WHERE LEFT(name, CHAR_LENGTH(?)) = ?)")) {
                    statement.setString(1, foodPrefix);
                    statement.setString(2, foodPrefix);
                    statement.executeUpdate();
                }
                for (long orderId : testOrderIds) {
                    try (PreparedStatement statement = connection.prepareStatement("DELETE FROM orders WHERE id = ?")) {
                        statement.setLong(1, orderId);
                        statement.executeUpdate();
                    }
                }
                try (PreparedStatement statement = connection.prepareStatement(
                        "DELETE FROM foods WHERE LEFT(name, CHAR_LENGTH(?)) = ?")) {
                    statement.setString(1, foodPrefix);
                    statement.setString(2, foodPrefix);
                    statement.executeUpdate();
                }
                try (PreparedStatement statement = connection.prepareStatement(
                        "DELETE FROM promotions WHERE LEFT(name, CHAR_LENGTH(?)) = ?")) {
                    statement.setString(1, promotionPrefix);
                    statement.setString(2, promotionPrefix);
                    statement.executeUpdate();
                }
                try (PreparedStatement statement = connection.prepareStatement(
                        "DELETE FROM categories WHERE LEFT(name, CHAR_LENGTH(?)) = ? "
                                + "AND NOT EXISTS (SELECT 1 FROM foods WHERE foods.category_id = categories.id)")) {
                    statement.setString(1, categoryPrefix);
                    statement.setString(2, categoryPrefix);
                    statement.executeUpdate();
                }
                connection.commit();
            } catch (SQLException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    exception.addSuppressed(rollbackFailure);
                }
                throw exception;
            } finally {
                connection.setAutoCommit(originalAutoCommit);
            }
        }
    }

    @Test
    void adminCrudFilteringOptionalPromotionsAndOrderSnapshotsUseRealMySql() throws Exception {
        Category first = createCategory("alpha");
        Category second = createCategory("beta");
        long usablePromotion = insertPromotion("usable", true, LocalDateTime.now().minusDays(1),
                LocalDateTime.now().plusDays(1));
        long expiredPromotion = insertPromotion("expired", false, LocalDateTime.now().minusDays(2),
                LocalDateTime.now().minusDays(1));

        Food food = service.create(foodName("lunch"), first.id(), new BigDecimal("1250.5"),
                "  Món kiểm thử  ", "  images/test.png  ", usablePromotion, true);
        assertEquals(new BigDecimal("1250.50"), food.price());
        assertEquals("Món kiểm thử", food.description());
        assertEquals("images/test.png", food.imagePath());
        assertEquals(usablePromotion, food.promotionId());
        assertTrue(service.findAll().stream().anyMatch(item -> item.id() == food.id()));
        assertTrue(service.findAvailable().stream().anyMatch(item -> item.id() == food.id()));
        assertEquals(food, service.findById(food.id()).orElseThrow());
        assertTrue(service.search(marker, first.id(), true).stream().anyMatch(item -> item.id() == food.id()));
        assertFalse(service.search(marker, second.id(), null).stream().anyMatch(item -> item.id() == food.id()));
        assertTrue(service.findCategories().stream().anyMatch(item -> item.id() == first.id()));
        assertTrue(service.findPromotions().stream().anyMatch(item -> item.id() == usablePromotion));
        assertTrue(service.findPromotions().stream().anyMatch(item -> item.id() == expiredPromotion));
        assertTrue(service.findUsablePromotions().stream().anyMatch(item -> item.id() == usablePromotion));
        assertFalse(service.findUsablePromotions().stream().anyMatch(item -> item.id() == expiredPromotion));

        Food optionalFields = service.create(foodName("optional"), first.id(), BigDecimal.ONE,
                "  ", "  ", null, false);
        assertNull(optionalFields.description());
        assertNull(optionalFields.imagePath());
        assertThrows(BusinessException.class, () -> service.create("  ", first.id(), BigDecimal.ONE,
                null, null, null, true));
        assertThrows(BusinessException.class, () -> service.create("x".repeat(121), first.id(), BigDecimal.ONE,
                null, null, null, true));
        assertThrows(BusinessException.class, () -> service.create(foodName("long-description"), first.id(), BigDecimal.ONE,
                "x".repeat(501), null, null, true));
        assertThrows(BusinessException.class, () -> service.create(foodName("long-path"), first.id(), BigDecimal.ONE,
                null, "x".repeat(501), null, true));
        assertThrows(BusinessException.class, () -> service.create(foodName("negative"), first.id(), new BigDecimal("-0.01"),
                null, null, null, true));
        assertThrows(BusinessException.class, () -> service.create(foodName("scale"), first.id(), new BigDecimal("1.001"),
                null, null, null, true));
        assertThrows(BusinessException.class, () -> service.create(foodName("precision"), first.id(),
                new BigDecimal("10000000000.00"), null, null, null, true));
        assertThrows(BusinessException.class, () -> service.create(foodName("missing-category"), Long.MAX_VALUE,
                BigDecimal.ONE, null, null, null, true));
        assertThrows(BusinessException.class, () -> service.create(foodName("missing-promo"), first.id(),
                BigDecimal.ONE, null, null, Long.MAX_VALUE, true));
        assertThrows(BusinessException.class, () -> service.create(foodName("expired-promo"), first.id(),
                BigDecimal.ONE, null, null, expiredPromotion, true));
        assertThrows(BusinessException.class, () -> service.create(food.name().toUpperCase(), first.id(),
                BigDecimal.ONE, null, null, null, true));
        Food duplicateName = service.create(foodName("duplicate"), first.id(), BigDecimal.ONE,
                null, null, null, false);

        long orderId = insertCancelledOrderWithSnapshot(food);
        Food updated = service.update(food.id(), food.name(), second.id(), new BigDecimal("1500.75"),
                "Mô tả đã sửa", "images/updated.png", usablePromotion, true);
        assertEquals(food.name(), updated.name(), "Updating while keeping the current name is valid");
        assertEquals(second.id(), updated.categoryId());
        assertEquals(new BigDecimal("1500.75"), updated.price());
        assertEquals("Mô tả đã sửa", updated.description());
        assertEquals("images/updated.png", updated.imagePath());
        assertThrows(BusinessException.class, () -> service.update(updated.id(), duplicateName.name(), second.id(),
                BigDecimal.ONE, null, null, null, false));
        assertSnapshotUnchanged(orderId, food);

        Food stopped = service.stopSelling(food.id());
        assertFalse(stopped.available());
        assertFalse(service.findAvailable().stream().anyMatch(item -> item.id() == food.id()));
        assertTrue(service.search(marker, second.id(), false).stream().anyMatch(item -> item.id() == food.id()));
        assertTrue(service.hasOrderDetails(food.id()));
        assertThrows(BusinessException.class, () -> service.delete(food.id()));

        Food removable = service.create(foodName("removable"), first.id(), BigDecimal.ZERO,
                null, null, null, false);
        assertTrue(service.startSelling(removable.id()).available());
        service.delete(removable.id());
        assertTrue(service.findById(removable.id()).isEmpty());
        assertTrue(service.findById(Long.MAX_VALUE).isEmpty());
    }

    @Test
    void inactiveCategoriesRejectSellingOperationsAndAllowStoppedFoodPreservation() throws Exception {
        Category active = createCategory("active");
        Category inactive = createCategory("inactive");
        categoryDao.setActive(inactive.id(), false);

        assertThrows(BusinessException.class, () -> service.create(foodName("forbidden"), inactive.id(),
                BigDecimal.ONE, null, null, null, true));
        Food stopped = service.create(foodName("stopped"), inactive.id(), BigDecimal.ONE,
                null, null, null, false);
        assertFalse(stopped.available());
        assertThrows(BusinessException.class, () -> service.startSelling(stopped.id()));
        assertFalse(service.findById(stopped.id()).orElseThrow().available());

        Food selling = service.create(foodName("selling"), active.id(), BigDecimal.ONE,
                null, null, null, true);
        assertThrows(BusinessException.class, () -> service.update(selling.id(), selling.name(), inactive.id(),
                selling.price(), null, null, null, false),
                "A currently selling food cannot be moved to an inactive category in the same save");
        assertEquals(active.id(), service.findById(selling.id()).orElseThrow().categoryId());
        assertTrue(service.findById(selling.id()).orElseThrow().available());

        service.stopSelling(selling.id());
        Food moved = service.update(selling.id(), selling.name(), inactive.id(), selling.price(),
                null, null, null, false);
        assertEquals(inactive.id(), moved.categoryId());
        assertFalse(moved.available());
        assertFalse(service.findAvailable().stream().anyMatch(food -> food.id() == moved.id()));
    }

    @Test
    @Timeout(value = 60, unit = TimeUnit.SECONDS)
    void categoryDeactivationSerializesWithFoodActivationCreationAndTransfer() throws Exception {
        Category activateRaceCategory = createCategory("race-activate");
        Food stopped = service.create(foodName("race-activate"), activateRaceCategory.id(),
                BigDecimal.ONE, null, null, null, false);
        race(() -> service.startSelling(stopped.id()), () -> categoryService.deactivate(activateRaceCategory.id()));
        assertNoAvailableFoodInInactiveCategory(activateRaceCategory.id());
        Food afterActivationRace = service.findById(stopped.id()).orElseThrow();
        assertTrue(categoryDao.findById(activateRaceCategory.id()).orElseThrow().active()
                || !afterActivationRace.available());

        Category createRaceCategory = createCategory("race-create");
        race(() -> service.create(foodName("race-create"), createRaceCategory.id(), BigDecimal.ONE,
                        null, null, null, true),
                () -> categoryService.deactivate(createRaceCategory.id()));
        Food createdDuringRace = service.findAll().stream().filter(food -> food.name().equals(foodName("race-create")))
                .findFirst().orElse(null);
        assertNoAvailableFoodInInactiveCategory(createRaceCategory.id());
        if (createdDuringRace != null) {
            assertTrue(createdDuringRace.available());
            assertTrue(categoryDao.findById(createRaceCategory.id()).orElseThrow().active());
        }

        Category source = createCategory("race-source");
        Category target = createCategory("race-target");
        Food moving = service.create(foodName("race-move"), source.id(), BigDecimal.ONE,
                null, null, null, true);
        race(() -> service.update(moving.id(), moving.name(), target.id(), moving.price(),
                        moving.description(), moving.imagePath(), moving.promotionId(), true),
                () -> categoryService.deactivate(target.id()));
        Food finalFood = service.findById(moving.id()).orElseThrow();
        assertNoAvailableFoodInInactiveCategory(target.id());
        assertTrue(finalFood.categoryId() == source.id() || finalFood.categoryId() == target.id());
    }

    @Test
    @Timeout(value = 60, unit = TimeUnit.SECONDS)
    void movingFoodsInOppositeDirectionsLocksCategoryIdsInAscendingOrder() throws Exception {
        Category low = createCategory("move-low");
        Category high = createCategory("move-high");
        Food lowFood = service.create(foodName("low-food"), low.id(), BigDecimal.ONE,
                null, null, null, false);
        Food highFood = service.create(foodName("high-food"), high.id(), BigDecimal.ONE,
                null, null, null, false);

        race(() -> service.update(lowFood.id(), lowFood.name(), high.id(), lowFood.price(),
                        lowFood.description(), lowFood.imagePath(), null, false),
                () -> service.update(highFood.id(), highFood.name(), low.id(), highFood.price(),
                        highFood.description(), highFood.imagePath(), null, false), true);

        assertEquals(high.id(), service.findById(lowFood.id()).orElseThrow().categoryId());
        assertEquals(low.id(), service.findById(highFood.id()).orElseThrow().categoryId());
    }

    @Test
    @Timeout(value = 45, unit = TimeUnit.SECONDS)
    void concurrentOrderDetailInsertAndFoodDeleteRespectTheForeignKey() throws Exception {
        Category category = createCategory("fk-race");
        Food food = service.create(foodName("fk-race"), category.id(), BigDecimal.ONE,
                null, null, null, false);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CyclicBarrier barrier = new CyclicBarrier(2);
        try {
            Future<String> orderInsert = executor.submit(() -> insertOrderDetailRacingDelete(food, barrier));
            Future<String> foodDelete = executor.submit(() -> deleteFoodRacingOrderDetail(food.id(), barrier));
            String insertResult = orderInsert.get(15, TimeUnit.SECONDS);
            String deleteResult = foodDelete.get(15, TimeUnit.SECONDS);
            assertTrue(List.of("INSERTED", "FOOD_DELETED_FIRST", "RETRY").contains(insertResult));
            assertTrue(List.of("DELETED", "BLOCKED", "RETRY").contains(deleteResult));
            boolean foodExists = service.findById(food.id()).isPresent();
            boolean hasDetails = orderDetailExists(food.id());
            assertTrue(foodExists || !hasDetails, "A missing food cannot retain order detail references");
            if ("INSERTED".equals(insertResult)) assertTrue(foodExists && hasDetails);
            if ("DELETED".equals(deleteResult)) assertFalse(foodExists || hasDetails);
            if ("BLOCKED".equals(deleteResult)) assertTrue(foodExists && hasDetails);
        } finally {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS), "Concurrent FK test workers did not stop");
        }
    }

    private Category createCategory(String suffix) throws SQLException {
        long id = categoryDao.create(categoryName(suffix), "Dữ liệu integration test");
        return categoryDao.findById(id).orElseThrow();
    }

    private long insertPromotion(String suffix, boolean active, LocalDateTime startsAt, LocalDateTime endsAt)
            throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO promotions(name, discount_percent, starts_at, ends_at, is_active) "
                             + "VALUES(?, 10.00, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, promotionName(suffix));
            statement.setTimestamp(2, java.sql.Timestamp.valueOf(startsAt));
            statement.setTimestamp(3, java.sql.Timestamp.valueOf(endsAt));
            statement.setBoolean(4, active);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                assertTrue(keys.next());
                return keys.getLong(1);
            }
        }
    }

    private long insertCancelledOrderWithSnapshot(Food food) throws SQLException {
        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try {
                long orderId = insertCancelledOrder(connection);
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO order_details(order_id, food_id, food_name_snapshot, quantity, unit_price) "
                                + "VALUES(?, ?, ?, 1, ?)")) {
                    statement.setLong(1, orderId);
                    statement.setLong(2, food.id());
                    statement.setString(3, food.name());
                    statement.setBigDecimal(4, food.price());
                    statement.executeUpdate();
                }
                connection.commit();
                return orderId;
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

    private String insertOrderDetailRacingDelete(Food food, CyclicBarrier barrier) throws Exception {
        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try {
                long orderId = insertCancelledOrder(connection);
                barrier.await(5, TimeUnit.SECONDS);
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO order_details(order_id, food_id, food_name_snapshot, quantity, unit_price) "
                                + "VALUES(?, ?, ?, 1, ?)")) {
                    statement.setLong(1, orderId);
                    statement.setLong(2, food.id());
                    statement.setString(3, food.name());
                    statement.setBigDecimal(4, food.price());
                    statement.executeUpdate();
                }
                connection.commit();
                return "INSERTED";
            } catch (SQLException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    exception.addSuppressed(rollbackFailure);
                }
                if (exception.getErrorCode() == 1452) return "FOOD_DELETED_FIRST";
                if (exception.getErrorCode() == 1213 || exception.getErrorCode() == 1205) return "RETRY";
                throw exception;
            }
        }
    }

    private String deleteFoodRacingOrderDetail(long foodId, CyclicBarrier barrier) throws Exception {
        barrier.await(5, TimeUnit.SECONDS);
        try {
            service.delete(foodId);
            return "DELETED";
        } catch (BusinessException exception) {
            if (exception.getMessage().contains("chi tiết đơn hàng")) return "BLOCKED";
            if (exception.getMessage().contains("đang được cập nhật đồng thời")) return "RETRY";
            throw exception;
        }
    }

    private boolean orderDetailExists(long foodId) throws SQLException {
        return foodDao.hasOrderDetails(foodId);
    }

    private long insertCancelledOrder(Connection connection) throws SQLException {
        long tableId;
        long adminId;
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT (SELECT id FROM restaurant_tables ORDER BY id LIMIT 1), "
                        + "(SELECT id FROM users WHERE username = 'admin' LIMIT 1)");
             ResultSet rows = statement.executeQuery()) {
            if (!rows.next()) throw new SQLException("Thiếu dữ liệu demo cần cho test FK.");
            tableId = rows.getLong(1);
            adminId = rows.getLong(2);
        }
        long orderId;
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO orders(table_id, created_by, status, opened_at, closed_at) "
                        + "VALUES(?, ?, 'CANCELLED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
                Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, tableId);
            statement.setLong(2, adminId);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("MySQL không trả về ID order test.");
                orderId = keys.getLong(1);
                testOrderIds.add(orderId);
            }
        }
        return orderId;
    }

    private void assertSnapshotUnchanged(long orderId, Food original) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT food_name_snapshot, unit_price FROM order_details WHERE order_id = ? AND food_id = ?")) {
            statement.setLong(1, orderId);
            statement.setLong(2, original.id());
            try (ResultSet rows = statement.executeQuery()) {
                assertTrue(rows.next());
                assertEquals(original.name(), rows.getString(1));
                assertEquals(0, original.price().compareTo(rows.getBigDecimal(2)));
            }
        }
    }

    private void assertNoAvailableFoodInInactiveCategory(long categoryId) throws Exception {
        Category category = categoryDao.findById(categoryId).orElseThrow();
        List<Food> availableFoods = service.search(null, categoryId, true);
        assertTrue(category.active() || availableFoods.isEmpty(),
                "An inactive category must not contain a food currently available for sale");
    }

    private static void race(CheckedOperation first, CheckedOperation second) throws Exception {
        race(first, second, false);
    }

    private static void race(CheckedOperation first, CheckedOperation second, boolean requireBothSuccess) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CyclicBarrier barrier = new CyclicBarrier(2);
        try {
            Future<Boolean> firstResult = executor.submit(() -> runAtBarrier(barrier, first));
            Future<Boolean> secondResult = executor.submit(() -> runAtBarrier(barrier, second));
            boolean firstSucceeded = getRaceResult(firstResult);
            boolean secondSucceeded = getRaceResult(secondResult);
            if (requireBothSuccess) {
                assertTrue(firstSucceeded, "First move should complete");
                assertTrue(secondSucceeded, "Second move should complete");
            }
        } finally {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS), "Concurrent test workers did not stop");
        }
    }

    private static boolean runAtBarrier(CyclicBarrier barrier, CheckedOperation operation) throws Exception {
        barrier.await(5, TimeUnit.SECONDS);
        try {
            operation.run();
            return true;
        } catch (BusinessException expectedRaceOutcome) {
            return false;
        }
    }

    private static boolean getRaceResult(Future<Boolean> future)
            throws InterruptedException, ExecutionException, TimeoutException {
        return future.get(15, TimeUnit.SECONDS);
    }

    private String categoryName(String suffix) {
        return CATEGORY_PREFIX + marker + "_" + suffix;
    }

    private String foodName(String suffix) {
        return FOOD_PREFIX + marker + "_" + suffix;
    }

    private String promotionName(String suffix) {
        return PROMOTION_PREFIX + marker + "_" + suffix;
    }

    @FunctionalInterface
    private interface CheckedOperation {
        void run() throws Exception;
    }
}
