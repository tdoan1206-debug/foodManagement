package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.model.Food;
import com.foodmanagement.model.FoodOrder;
import com.foodmanagement.model.OrderDetail;
import com.foodmanagement.model.RestaurantTable;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.service.AuthenticationService;
import com.foodmanagement.service.BusinessException;
import com.foodmanagement.service.FoodService;
import com.foodmanagement.service.OrderService;
import com.foodmanagement.service.RestaurantTableService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class OrderItemAddIntegrationTest {
    private final RestaurantTableDao tableDao = new RestaurantTableDao();
    private final OrderDao orderDao = new OrderDao();
    private final UserAccountDao accounts = new UserAccountDao();
    private final CategoryDao categoryDao = new CategoryDao();
    private final FoodDao foodDao = new FoodDao();
    private final PromotionDao promotionDao = new PromotionDao();

    private String fixturePrefix;
    private Baseline baseline;
    private SessionManager adminSessions;
    private OrderService adminOrders;
    private RestaurantTableService tableService;
    private FoodService foodService;
    private RestaurantTable table;
    private Food regularFood;
    private Food inactivePromotionFood;
    private Food unavailableFood;
    private Food inactiveCategoryFood;
    private long inactiveCategoryId;
    private long currentPromotionId;
    private FoodOrder order;

    @BeforeEach
    void createIsolatedDatabaseFixture() throws Exception {
        Assumptions.assumeTrue(Boolean.getBoolean("foodmanagement.integrationTest")
                        && com.foodmanagement.config.TestDatabaseSettings.isConfigured(),
                "NOT TESTED: enable integration tests and configure local database.properties");
        baseline = snapshot();
        fixturePrefix = "testday6add_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12) + "_";

        adminSessions = login("admin", "Demo@123");
        adminOrders = new OrderService(orderDao, accounts, adminSessions);
        tableService = new RestaurantTableService(tableDao, accounts, adminSessions);
        foodService = new FoodService(foodDao, categoryDao, promotionDao, accounts, adminSessions);

        long activeCategoryId = categoryDao.create(fixturePrefix + "active_category", "Order item fixture");
        inactiveCategoryId = categoryDao.create(fixturePrefix + "inactive_category", "Order item fixture");
        assertTrue(categoryDao.setActive(inactiveCategoryId, false));
        LocalDateTime now = LocalDateTime.now().withNano(0);
        currentPromotionId = promotionDao.create(fixturePrefix + "current_promotion",
                new BigDecimal("12.50"), now.minusDays(1), now.plusDays(1), true);
        long expiredPromotionId = promotionDao.create(fixturePrefix + "expired_promotion",
                new BigDecimal("25.00"), now.minusDays(4), now.minusDays(3), true);
        long inactivePromotionId = promotionDao.create(fixturePrefix + "inactive_promotion",
                new BigDecimal("30.00"), now.minusDays(1), now.plusDays(1), false);

        regularFood = foodDao.create(fixturePrefix + "regular_food", activeCategoryId, expiredPromotionId,
                new BigDecimal("123.45"), "Expired promotion must not discount this line", null, true);
        inactivePromotionFood = foodDao.create(fixturePrefix + "inactive_promo_food", activeCategoryId,
                inactivePromotionId, new BigDecimal("87.65"), "Inactive promotion must not discount this line",
                null, true);
        unavailableFood = foodDao.create(fixturePrefix + "unavailable_food", activeCategoryId, null,
                new BigDecimal("45.00"), null, null, true);
        foodDao.setAvailable(unavailableFood.id(), false);
        inactiveCategoryFood = foodDao.create(fixturePrefix + "inactive_category_food", inactiveCategoryId,
                null, new BigDecimal("52.00"), null, null, false);
        setFoodAvailableDirectly(inactiveCategoryFood.id(), true);

        table = tableService.create(fixturePrefix + "table", 4, "Prompt 2.4 integration fixture");
        order = adminOrders.openOrCreateForTable(table.id());
    }

    @AfterEach
    void removeOnlyRowsUnderThisFixturePrefixAndCompareBaseline() throws Exception {
        if (fixturePrefix == null) return;
        cleanupFixtures();
        Baseline after = snapshot();
        assertEquals(baseline, after, "Prompt 2.4/2.5 integration fixture cleanup must preserve the live DB baseline");
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void readsAvailableMenuAndStoresRawPriceEvenForExpiredOrInactivePromotion() throws Exception {
        SessionManager staffSessions = login("nhanvien1", "Demo@123");
        var staffCategories = new com.foodmanagement.service.CategoryService(categoryDao, accounts, staffSessions);
        assertTrue(staffCategories.findActiveForSales().stream().anyMatch(c -> c.id() != inactiveCategoryId));
        assertFalse(staffCategories.findActiveForSales().stream().anyMatch(c -> c.id() == inactiveCategoryId));
        assertThrows(SecurityException.class, staffCategories::findActive,
                "STAFF sales access must not grant category management access");

        List<Food> menu = new FoodService(foodDao, categoryDao, promotionDao, accounts, staffSessions).findAvailable();
        assertTrue(menu.stream().anyMatch(food -> food.id() == regularFood.id()));
        assertTrue(menu.stream().anyMatch(food -> food.id() == inactivePromotionFood.id()));
        assertFalse(menu.stream().anyMatch(food -> food.id() == unavailableFood.id()));
        assertFalse(menu.stream().anyMatch(food -> food.id() == inactiveCategoryFood.id()));

        OrderDetail expiredPromoLine = adminOrders.addFoodToOpenOrder(order.id(), regularFood.id(), 1);
        OrderDetail inactivePromoLine = adminOrders.addFoodToOpenOrder(order.id(), inactivePromotionFood.id(), 1);
        List<OrderDetail> persisted = orderDao.findDetailsByOrderId(order.id());
        assertEquals(2, persisted.size());
        assertEquals(new BigDecimal("123.45"), persisted.stream()
                .filter(detail -> detail.foodId() == regularFood.id()).findFirst().orElseThrow().unitPrice());
        assertEquals(new BigDecimal("87.65"), persisted.stream()
                .filter(detail -> detail.foodId() == inactivePromotionFood.id()).findFirst().orElseThrow().unitPrice());
        assertEquals(expiredPromoLine, persisted.stream().filter(detail -> detail.id() == expiredPromoLine.id())
                .findFirst().orElseThrow());
        assertEquals(inactivePromoLine, persisted.stream().filter(detail -> detail.id() == inactivePromoLine.id())
                .findFirst().orElseThrow());
        var salesMenu = foodService.findAvailableForSales();
        assertNull(salesMenu.stream().filter(item -> item.food().id() == regularFood.id())
                .findFirst().orElseThrow().promotion());
        assertNull(salesMenu.stream().filter(item -> item.food().id() == inactivePromotionFood.id())
                .findFirst().orElseThrow().promotion());
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void recommendationComboRollsBackOrderAndFirstWrittenLineWhenSecondInsertFails() throws Exception {
        RestaurantTable available = tableService.create(fixturePrefix + "rollback_table", 4,
                "Atomic recommendation rollback");
        var failingDao = new OrderDao(() -> failAfterSecondComboInsert(DatabaseConnection.open()));
        var comboOrders = new OrderService(failingDao, accounts, adminSessions);
        long beforeDetails = count("SELECT COUNT(*) FROM order_details WHERE order_id IN "
                + "(SELECT id FROM orders WHERE table_id = ?)", available.id());

        assertThrows(SQLException.class, () -> comboOrders.addRecommendationToTable(available.id(), null, List.of(
                new RecommendationLineRequest(regularFood.id(), 1, regularFood.price(), regularFood.promotionId(), null, null, null),
                new RecommendationLineRequest(inactivePromotionFood.id(), 1, inactivePromotionFood.price(),
                        inactivePromotionFood.promotionId(), null, null, null))));

        assertEquals(0, count("SELECT COUNT(*) FROM orders WHERE table_id = ?", available.id()),
                "New OPEN order must roll back with the failed combo.");
        assertEquals(beforeDetails, count("SELECT COUNT(*) FROM order_details WHERE order_id IN "
                + "(SELECT id FROM orders WHERE table_id = ?)", available.id()));
        assertFalse(tableDao.findAll().stream().filter(row -> row.id() == available.id())
                .findFirst().orElseThrow().hasOpenOrder());
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void recommendationComboCreatesOnceThenMergesBySnapshotOnOccupiedTable() throws Exception {
        RestaurantTable available = tableService.create(fixturePrefix + "combo_table", 4,
                "Atomic recommendation success");
        List<RecommendationLineRequest> combo = List.of(
                new RecommendationLineRequest(regularFood.id(), 1, regularFood.price(), regularFood.promotionId(), null, null, null),
                new RecommendationLineRequest(inactivePromotionFood.id(), 1, inactivePromotionFood.price(),
                        inactivePromotionFood.promotionId(), null, null, null));
        var first = adminOrders.addRecommendationToTable(available.id(), null, combo);
        assertEquals(RecommendationOrderAddResult.Status.ADDED, first.status());
        assertEquals(2, orderDao.findDetailsByOrderId(first.order().id()).size());
        assertEquals(1, count("SELECT COUNT(*) FROM orders WHERE table_id = ? AND status = 'OPEN'", available.id()));
        assertEquals(0, count("SELECT COUNT(*) FROM invoices WHERE order_id = ?", first.order().id()));

        OrderDetail original = orderDao.findDetailsByOrderId(first.order().id()).stream()
                .filter(detail -> detail.foodId() == regularFood.id()).findFirst().orElseThrow();
        adminOrders.updateDetailNote(first.order().id(), original.id(), "Không hành lá");
        var second = adminOrders.addRecommendationToTable(available.id(), first.order().id(), List.of(
                new RecommendationLineRequest(regularFood.id(), 1, regularFood.price(), regularFood.promotionId(),
                        null, null, null)));
        assertEquals(first.order().id(), second.order().id(), "Occupied table must reuse its OPEN order.");
        List<OrderDetail> lines = orderDao.findDetailsByOrderId(first.order().id());
        OrderDetail noted = lines.stream().filter(detail -> detail.id() == original.id()).findFirst().orElseThrow();
        assertEquals("Không hành lá", noted.note());
        assertEquals(1, noted.quantity(), "A noted line must not be merged or overwritten.");
        assertEquals(3, lines.size(), "The repeat add must create a separate line beside a noted snapshot.");
        assertEquals(1, count("SELECT COUNT(*) FROM orders WHERE table_id = ? AND status = 'OPEN'", available.id()));
        assertEquals(0, count("SELECT COUNT(*) FROM invoices WHERE order_id = ?", first.order().id()));
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void recommendationPreviewCannotWriteAfterTableOrFoodPriceChanges() throws Exception {
        RestaurantTable available = tableService.create(fixturePrefix + "stale_table", 4, "Stale preview");
        FoodOrder appeared = adminOrders.openOrCreateForTable(available.id());
        var tableChanged = adminOrders.addRecommendationToTable(available.id(), null, List.of(
                new RecommendationLineRequest(regularFood.id(), 1, regularFood.price(), regularFood.promotionId(),
                        null, null, null)));
        assertEquals(RecommendationOrderAddResult.Status.ORDER_CHANGED, tableChanged.status());
        assertTrue(orderDao.findDetailsByOrderId(appeared.id()).isEmpty());

        BigDecimal oldPrice = regularFood.price();
        foodDao.update(regularFood.id(), regularFood.name(), regularFood.categoryId(), regularFood.promotionId(),
                oldPrice.add(new BigDecimal("1.00")), regularFood.description(), regularFood.imagePath(), true);
        RestaurantTable another = tableService.create(fixturePrefix + "stale_price_table", 4, "Stale price");
        var priceChanged = adminOrders.addRecommendationToTable(another.id(), null, List.of(
                new RecommendationLineRequest(regularFood.id(), 1, oldPrice, regularFood.promotionId(), null, null, null)));
        assertEquals(RecommendationOrderAddResult.Status.PRICE_CHANGED, priceChanged.status());
        assertEquals(0, count("SELECT COUNT(*) FROM orders WHERE table_id = ?", another.id()));
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void recommendationPreviewCannotWriteWhenLinkedPromotionChanges() throws Exception {
        long linkedPromotionId = inactivePromotionFood.promotionId();
        assertNotNull(linkedPromotionId);
        assertTrue(promotionDao.setActive(linkedPromotionId, true));
        RestaurantTable available = tableService.create(fixturePrefix + "stale_promo_table", 4,
                "Stale promotion");
        var changed = adminOrders.addRecommendationToTable(available.id(), null, List.of(
                new RecommendationLineRequest(inactivePromotionFood.id(), 1, inactivePromotionFood.price(),
                        linkedPromotionId, null, null, null)));
        assertEquals(RecommendationOrderAddResult.Status.PRICE_CHANGED, changed.status());
        assertEquals(0, count("SELECT COUNT(*) FROM orders WHERE table_id = ?", available.id()));
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void recommendationRollsBackIfInitiatingSessionEndsBeforeCommit() throws Exception {
        RestaurantTable available = tableService.create(fixturePrefix + "session_table", 4, "Session guard");
        var guardedDao = new OrderDao(() -> endSessionAfterFirstComboInsert(DatabaseConnection.open(),
                adminSessions, adminSessions.requireSession()));
        var guardedOrders = new OrderService(guardedDao, accounts, adminSessions);
        assertThrows(SecurityException.class, () -> guardedOrders.addRecommendationToTable(available.id(), null,
                List.of(new RecommendationLineRequest(regularFood.id(), 1, regularFood.price(),
                        regularFood.promotionId(), null, null, null))));
        assertEquals(0, count("SELECT COUNT(*) FROM orders WHERE table_id = ?", available.id()));
        assertEquals(0, count("SELECT COUNT(*) FROM order_details WHERE order_id IN "
                + "(SELECT id FROM orders WHERE table_id = ?)", available.id()));
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void recommendationOperationIdIsIdempotentAndLaterOperationRemainsAllowed() throws Exception {
        RestaurantTable available = tableService.create(fixturePrefix + "idempotent_table", 4, "Idempotent add");
        var recommendationService = new com.foodmanagement.service.RecommendationOrderService(adminOrders,
                null, null, new com.foodmanagement.service.OrderPricingService());
        var preview = new com.foodmanagement.service.RecommendationOrderPreview("Validated option", List.of(
                new com.foodmanagement.service.RecommendationOrderPreview.Line(regularFood.id(), regularFood.name(),
                        1, regularFood.price(), null, BigDecimal.ZERO.setScale(2), regularFood.price(), false,
                        regularFood.promotionId(), null, null)), regularFood.price());
        UUID operationId = UUID.randomUUID();
        var first = recommendationService.add(operationId, adminSessions.requireSession(), available.id(), null, preview);
        assertThrows(BusinessException.class, () -> recommendationService.add(operationId,
                adminSessions.requireSession(), available.id(), null, preview));

        var later = recommendationService.add(UUID.randomUUID(), adminSessions.requireSession(), available.id(),
                first.order().id(), preview);
        assertEquals(first.order().id(), later.order().id());
        assertEquals(1, count("SELECT COUNT(*) FROM orders WHERE table_id = ? AND status = 'OPEN'", available.id()));
        assertEquals(2, orderDao.findDetailsByOrderId(first.order().id()).getFirst().quantity());
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void concurrentRecommendationAddsForSameAvailableTableDoNotCreateTwoOrders() throws Exception {
        RestaurantTable available = tableService.create(fixturePrefix + "concurrent_combo_table", 4,
                "Concurrent recommendation");
        var combo = List.of(new RecommendationLineRequest(regularFood.id(), 1, regularFood.price(),
                regularFood.promotionId(), null, null, null));
        var start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<RecommendationOrderAddResult> first = executor.submit(() -> {
                start.await(); return adminOrders.addRecommendationToTable(available.id(), null, combo);
            });
            Future<RecommendationOrderAddResult> second = executor.submit(() -> {
                start.await(); return adminOrders.addRecommendationToTable(available.id(), null, combo);
            });
            start.countDown();
            List<RecommendationOrderAddResult> results = List.of(first.get(15, TimeUnit.SECONDS),
                    second.get(15, TimeUnit.SECONDS));
            assertEquals(1, results.stream().filter(result -> result.status()
                    == RecommendationOrderAddResult.Status.ADDED).count());
            assertEquals(1, results.stream().filter(result -> result.status()
                    == RecommendationOrderAddResult.Status.ORDER_CHANGED).count());
            assertEquals(1, count("SELECT COUNT(*) FROM orders WHERE table_id = ? AND status = 'OPEN'", available.id()));
            assertEquals(1, count("SELECT COUNT(*) FROM order_details WHERE order_id IN "
                    + "(SELECT id FROM orders WHERE table_id = ?)", available.id()));
        } finally { executor.shutdownNow(); }
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void recalculatesAnOpenOrderFromTheCurrentPromotionStateAndFoodLink() throws Exception {
        adminOrders.addFoodToOpenOrder(order.id(), regularFood.id(), 1);
        var undiscounted = adminOrders.findSummaryByOrderId(order.id());
        assertEquals(new BigDecimal("123.45"), undiscounted.subtotal());
        assertEquals(new BigDecimal("0.00"), undiscounted.discountAmount());

        foodService.update(regularFood.id(), regularFood.name(), regularFood.categoryId(), regularFood.price(),
                regularFood.description(), regularFood.imagePath(), currentPromotionId, true);
        var active = adminOrders.findSummaryByOrderId(order.id());
        assertEquals(new BigDecimal("15.43"), active.discountAmount());
        assertEquals(new BigDecimal("108.02"), active.totalAmount());
        assertEquals(currentPromotionId, active.lines().getFirst().promotion().id());
        assertEquals(currentPromotionId, foodService.findAvailableForSales().stream()
                .filter(item -> item.food().id() == regularFood.id()).findFirst().orElseThrow()
                .promotion().id());

        LocalDateTime startsAt = LocalDateTime.now().minusDays(1);
        LocalDateTime endsAt = LocalDateTime.now().plusDays(1);
        assertTrue(promotionDao.update(currentPromotionId, fixturePrefix + "current_promotion",
                new BigDecimal("20.00"), startsAt, endsAt, true));
        var changedPercent = adminOrders.findSummaryByOrderId(order.id());
        assertEquals(new BigDecimal("24.69"), changedPercent.discountAmount());
        assertEquals(new BigDecimal("98.76"), changedPercent.totalAmount());

        assertTrue(promotionDao.setActive(currentPromotionId, false));
        var disabled = adminOrders.findSummaryByOrderId(order.id());
        assertEquals(new BigDecimal("0.00"), disabled.discountAmount());
        assertEquals(new BigDecimal("123.45"), disabled.totalAmount());
        assertNull(foodService.findAvailableForSales().stream()
                .filter(item -> item.food().id() == regularFood.id()).findFirst().orElseThrow().promotion());

        assertTrue(promotionDao.setActive(currentPromotionId, true));
        foodService.update(regularFood.id(), regularFood.name(), regularFood.categoryId(), regularFood.price(),
                regularFood.description(), regularFood.imagePath(), null, true);
        var unlinked = adminOrders.findSummaryByOrderId(order.id());
        assertEquals(new BigDecimal("0.00"), unlinked.discountAmount());
        assertEquals(new BigDecimal("123.45"), unlinked.totalAmount());
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void concurrentPromotionStateChangesNeverProduceMixedOrderAmounts() throws Exception {
        foodService.update(regularFood.id(), regularFood.name(), regularFood.categoryId(), regularFood.price(),
                regularFood.description(), regularFood.imagePath(), currentPromotionId, true);
        adminOrders.addFoodToOpenOrder(order.id(), regularFood.id(), 1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<?> writer = executor.submit(() -> {
                start.await();
                for (int i = 0; i < 20; i++) promotionDao.setActive(currentPromotionId, i % 2 == 0);
                return null;
            });
            Future<?> reader = executor.submit(() -> {
                start.await();
                for (int i = 0; i < 35; i++) {
                    var summary = adminOrders.findSummaryByOrderId(order.id());
                    BigDecimal discount = summary.discountAmount();
                    assertTrue(discount.compareTo(BigDecimal.ZERO) == 0
                                    || discount.compareTo(new BigDecimal("15.43")) == 0,
                            "A pricing read must see one complete promotion state");
                    assertEquals(summary.subtotal().subtract(discount), summary.totalAmount());
                }
                return null;
            });
            start.countDown();
            writer.get(15, TimeUnit.SECONDS);
            reader.get(15, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void mergesOnlyMatchingPriceSnapshotsAndPreservesOldUnitPriceAfterMenuPriceChange() throws Exception {
        OrderDetail first = adminOrders.addFoodToOpenOrder(order.id(), regularFood.id(), 1);
        OrderDetail merged = adminOrders.addFoodToOpenOrder(order.id(), regularFood.id(), 1);
        assertEquals(first.id(), merged.id());
        assertEquals(2, merged.quantity());
        assertEquals(new BigDecimal("123.45"), merged.unitPrice());

        foodDao.update(regularFood.id(), fixturePrefix + "REGULAR_FOOD", regularFood.categoryId(),
                regularFood.promotionId(), new BigDecimal("123.45"), regularFood.description(),
                regularFood.imagePath(), true);
        OrderDetail renamed = adminOrders.addFoodToOpenOrder(order.id(), regularFood.id(), 1);
        assertNotEquals(first.id(), renamed.id(), "A case-only name snapshot change must not merge under AI collation");
        assertEquals(fixturePrefix + "REGULAR_FOOD", renamed.foodNameSnapshot());
        assertEquals(new BigDecimal("123.45"), renamed.unitPrice());

        foodDao.update(regularFood.id(), fixturePrefix + "REGULAR_FOOD", regularFood.categoryId(),
                regularFood.promotionId(), new BigDecimal("150.00"), regularFood.description(),
                regularFood.imagePath(), true);
        OrderDetail newPrice = adminOrders.addFoodToOpenOrder(order.id(), regularFood.id(), 1);
        OrderDetail newPriceMerged = adminOrders.addFoodToOpenOrder(order.id(), regularFood.id(), 1);
        assertEquals(newPrice.id(), newPriceMerged.id());
        assertEquals(2, newPriceMerged.quantity());
        assertEquals(fixturePrefix + "regular_food", first.foodNameSnapshot());
        assertEquals(new BigDecimal("123.45"), first.unitPrice());
        assertEquals(fixturePrefix + "REGULAR_FOOD", newPrice.foodNameSnapshot());
        assertEquals(new BigDecimal("150.00"), newPrice.unitPrice());
        assertEquals(3, orderDao.findDetailsByOrderId(order.id()).size());
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void doesNotMergeIntoAnExistingLineWithANote() throws Exception {
        long notedDetailId = insertNotedDetail();

        OrderDetail added = adminOrders.addFoodToOpenOrder(order.id(), regularFood.id(), 1);

        assertNotEquals(notedDetailId, added.id());
        List<OrderDetail> details = orderDao.findDetailsByOrderId(order.id());
        assertEquals(2, details.size());
        assertEquals("Ít cay", details.stream().filter(detail -> detail.id() == notedDetailId)
                .findFirst().orElseThrow().note());
        assertNull(details.stream().filter(detail -> detail.id() == added.id()).findFirst().orElseThrow().note());
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void rejectsClosedOrdersUnavailableOrInvalidFoodsAndInvalidQuantities() throws Exception {
        long paidOrderId = insertClosedOrder("PAID");
        long cancelledOrderId = insertClosedOrder("CANCELLED");
        assertTrue(assertThrows(BusinessException.class,
                () -> adminOrders.addFoodToOpenOrder(paidOrderId, regularFood.id(), 1))
                .getMessage().contains("đã đóng"));
        assertTrue(assertThrows(BusinessException.class,
                () -> adminOrders.addFoodToOpenOrder(cancelledOrderId, regularFood.id(), 1))
                .getMessage().contains("đã đóng"));
        assertTrue(assertThrows(BusinessException.class,
                () -> adminOrders.addFoodToOpenOrder(order.id(), unavailableFood.id(), 1))
                .getMessage().contains("ngừng kinh doanh"));
        assertTrue(assertThrows(BusinessException.class,
                () -> adminOrders.addFoodToOpenOrder(order.id(), inactiveCategoryFood.id(), 1))
                .getMessage().contains("Danh mục"));
        assertTrue(assertThrows(BusinessException.class,
                () -> adminOrders.addFoodToOpenOrder(order.id(), Long.MAX_VALUE, 1))
                .getMessage().contains("Không tìm thấy món"));
        assertThrows(BusinessException.class, () -> adminOrders.addFoodToOpenOrder(order.id(), regularFood.id(), 0));
        assertThrows(BusinessException.class, () -> adminOrders.addFoodToOpenOrder(order.id(), regularFood.id(), 1001));
        assertTrue(orderDao.findDetailsByOrderId(order.id()).isEmpty());

        setTableActiveDirectly(false);
        assertTrue(assertThrows(BusinessException.class,
                () -> adminOrders.addFoodToOpenOrder(order.id(), regularFood.id(), 1))
                .getMessage().contains("ngừng hoạt động"));
        assertTrue(orderDao.findDetailsByOrderId(order.id()).isEmpty());
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void rollsBackAnInsertWhenReadBackFailsAfterTheWrite() throws Exception {
        OrderDao failingReadBackDao = new OrderDao(() -> failAfterDetailInsertReadBack(DatabaseConnection.open()));
        OrderService failingReadBackService = new OrderService(failingReadBackDao, accounts, adminSessions);

        SQLException failure = assertThrows(SQLException.class,
                () -> failingReadBackService.addFoodToOpenOrder(order.id(), regularFood.id(), 1));
        assertEquals("HY000", failure.getSQLState());
        assertTrue(orderDao.findDetailsByOrderId(order.id()).isEmpty(),
                "The inserted order detail must roll back when its persisted row cannot be read back");
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void concurrentCallsSerializeWithoutLosingQuantity() throws Exception {
        SessionManager staffSessions = login("nhanvien1", "Demo@123");
        OrderService staffOrders = new OrderService(orderDao, accounts, staffSessions);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<OrderDetail> adminCall = executor.submit(() -> {
                if (!start.await(5, TimeUnit.SECONDS)) throw new SQLException("Timed out waiting to start.");
                return adminOrders.addFoodToOpenOrder(order.id(), regularFood.id(), 1);
            });
            Future<OrderDetail> staffCall = executor.submit(() -> {
                if (!start.await(5, TimeUnit.SECONDS)) throw new SQLException("Timed out waiting to start.");
                return staffOrders.addFoodToOpenOrder(order.id(), regularFood.id(), 1);
            });
            start.countDown();
            adminCall.get(12, TimeUnit.SECONDS);
            staffCall.get(12, TimeUnit.SECONDS);
            List<OrderDetail> details = orderDao.findDetailsByOrderId(order.id());
            assertEquals(1, details.size());
            assertEquals(2, details.getFirst().quantity());
        } finally {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS), "Order workers must terminate promptly");
        }
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void concurrentStopSellingAndAddEitherCommitsBeforeStopOrIsRejected() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> add = executor.submit(() -> {
                if (!start.await(5, TimeUnit.SECONDS)) throw new SQLException("Timed out waiting to start.");
                try {
                    adminOrders.addFoodToOpenOrder(order.id(), regularFood.id(), 1);
                    return true;
                } catch (BusinessException expectedUnavailableRaceOutcome) {
                    return false;
                }
            });
            Future<?> stop = executor.submit(() -> {
                if (!start.await(5, TimeUnit.SECONDS)) throw new SQLException("Timed out waiting to start.");
                return foodService.stopSelling(regularFood.id());
            });
            start.countDown();
            boolean addCommitted = add.get(12, TimeUnit.SECONDS);
            stop.get(12, TimeUnit.SECONDS);
            List<OrderDetail> details = orderDao.findDetailsByOrderId(order.id());
            assertEquals(addCommitted ? 1 : 0, details.size());
            if (addCommitted) assertEquals(1, details.getFirst().quantity());
            assertFalse(foodDao.findById(regularFood.id()).orElseThrow().available());
        } finally {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS), "Order workers must terminate promptly");
        }
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void updatesRelativeQuantityAndPreservesTheHistoricalNameAndPriceSnapshot() throws Exception {
        OrderDetail original = adminOrders.addFoodToOpenOrder(order.id(), regularFood.id(), 1);
        OrderDetail increased = adminOrders.changeDetailQuantity(order.id(), original.id(), 1);
        assertEquals(2, increased.quantity());
        assertEquals(original.foodNameSnapshot(), increased.foodNameSnapshot());
        assertEquals(original.unitPrice(), increased.unitPrice());
        assertEquals(new BigDecimal("246.90"), adminOrders.findSummaryByOrderId(order.id()).subtotal());

        foodDao.update(regularFood.id(), fixturePrefix + "renamed_food", regularFood.categoryId(), null,
                new BigDecimal("200.00"), regularFood.description(), regularFood.imagePath(), true);
        BusinessException staleSnapshot = assertThrows(BusinessException.class,
                () -> adminOrders.changeDetailQuantity(order.id(), original.id(), 1));
        assertTrue(staleSnapshot.getMessage().contains("Tên hoặc giá"));
        OrderDetail decreased = adminOrders.changeDetailQuantity(order.id(), original.id(), -1);
        assertEquals(1, decreased.quantity(), "Decreasing remains valid after menu changes");
        assertEquals(original.foodNameSnapshot(), decreased.foodNameSnapshot());
        assertEquals(original.unitPrice(), decreased.unitPrice());
        assertEquals(new BigDecimal("123.45"), adminOrders.findSummaryByOrderId(order.id()).subtotal());
        assertTrue(assertThrows(BusinessException.class,
                () -> adminOrders.changeDetailQuantity(order.id(), original.id(), -1))
                .getMessage().contains("tối thiểu"));
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void editsUnicodeNotesAndDeletingLastLineLeavesAnEmptyOpenOccupiedOrder() throws Exception {
        OrderDetail detail = adminOrders.addFoodToOpenOrder(order.id(), regularFood.id(), 2);
        OrderDetail updated = adminOrders.updateDetailNote(order.id(), detail.id(), "  ít cay, không hành 🌶️  ");
        assertEquals("ít cay, không hành 🌶️", updated.note());
        assertEquals(new BigDecimal("246.90"), adminOrders.findSummaryByOrderId(order.id()).subtotal(),
                "Changing the note must not change the amount");
        assertThrows(BusinessException.class,
                () -> adminOrders.updateDetailNote(order.id(), detail.id(), "x".repeat(256)));

        OrderDetail cleared = adminOrders.updateDetailNote(order.id(), detail.id(), "   ");
        assertNull(cleared.note());
        adminOrders.deleteDetail(order.id(), detail.id());

        var summary = adminOrders.findSummaryByOrderId(order.id());
        assertTrue(summary.details().isEmpty());
        assertEquals(new BigDecimal("0.00"), summary.subtotal());
        assertEquals(com.foodmanagement.model.OrderStatus.OPEN, summary.order().status());
        assertEquals(com.foodmanagement.model.RestaurantTableStatus.OCCUPIED,
                tableDao.findAll().stream().filter(row -> row.id() == table.id()).findFirst().orElseThrow()
                        .serviceStatus());
        assertEquals(order.id(), adminOrders.openOrCreateForTable(table.id()).id());
        assertTrue(orderDao.findDetailsByOrderId(order.id()).isEmpty());
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void rejectsInvalidIncreasesButAllowsDecreaseAndDeleteAfterStopSelling() throws Exception {
        OrderDetail detail = adminOrders.addFoodToOpenOrder(order.id(), regularFood.id(), 2);
        foodService.stopSelling(regularFood.id());
        assertTrue(assertThrows(BusinessException.class,
                () -> adminOrders.changeDetailQuantity(order.id(), detail.id(), 1))
                .getMessage().contains("ngừng kinh doanh"));
        assertEquals(1, adminOrders.changeDetailQuantity(order.id(), detail.id(), -1).quantity());
        adminOrders.deleteDetail(order.id(), detail.id());
        assertTrue(adminOrders.findSummaryByOrderId(order.id()).details().isEmpty());
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void quantityLimitsAreEnforcedOnRelativeUpdates() throws Exception {
        OrderDetail detail = adminOrders.addFoodToOpenOrder(order.id(), regularFood.id(), 1000);
        assertTrue(assertThrows(BusinessException.class,
                () -> adminOrders.changeDetailQuantity(order.id(), detail.id(), 1))
                .getMessage().contains("vượt quá 1000"));
        assertTrue(assertThrows(BusinessException.class,
                () -> adminOrders.changeDetailQuantity(order.id(), detail.id(), 2))
                .getMessage().contains("không hợp lệ"));
        assertEquals(1000, orderDao.findDetailsByOrderId(order.id()).getFirst().quantity());
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void rejectsClosedAndForeignDetailsAndEnforcesSubtotalPrecision() throws Exception {
        OrderDetail line = adminOrders.addFoodToOpenOrder(order.id(), regularFood.id(), 1);
        long paidOrderId = insertClosedOrder("PAID");
        long cancelledOrderId = insertClosedOrder("CANCELLED");
        long paidDetailId = insertDetail(paidOrderId, regularFood);
        long cancelledDetailId = insertDetail(cancelledOrderId, regularFood);
        assertTrue(assertThrows(BusinessException.class,
                () -> adminOrders.changeDetailQuantity(paidOrderId, paidDetailId, 1))
                .getMessage().contains("đã đóng"));
        assertTrue(assertThrows(BusinessException.class,
                () -> adminOrders.changeDetailQuantity(cancelledOrderId, cancelledDetailId, 1))
                .getMessage().contains("đã đóng"));
        assertTrue(assertThrows(BusinessException.class,
                () -> adminOrders.updateDetailNote(cancelledOrderId, cancelledDetailId, "mới"))
                .getMessage().contains("đã đóng"));
        assertThrows(BusinessException.class, () -> adminOrders.updateDetailNote(order.id(), cancelledDetailId, "x"));

        adminOrders.deleteDetail(order.id(), line.id());
        Food highPrice = foodDao.create(fixturePrefix + "high_price", regularFood.categoryId(), null,
                new BigDecimal("9999999999.99"), "Precision boundary", null, true);
        OrderDetail highLine = adminOrders.addFoodToOpenOrder(order.id(), highPrice.id(), 100);
        assertEquals(new BigDecimal("999999999999.00"), adminOrders.findSummaryByOrderId(order.id()).subtotal());
        assertTrue(assertThrows(BusinessException.class,
                () -> adminOrders.changeDetailQuantity(order.id(), highLine.id(), 1))
                .getMessage().contains("DECIMAL(14,2)"));
        assertEquals(100, orderDao.findDetailsByOrderId(order.id()).stream()
                .filter(detail -> detail.id() == highLine.id()).findFirst().orElseThrow().quantity(),
                "An over-limit increment must roll back");
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void rollsBackQuantityWhenTheUpdatedDetailCannotBeReadBack() throws Exception {
        OrderDetail detail = adminOrders.addFoodToOpenOrder(order.id(), regularFood.id(), 1);
        OrderDao failingDao = new OrderDao(() -> failAfterOrderDetailReadBack(DatabaseConnection.open()));
        OrderService failingService = new OrderService(failingDao, accounts, adminSessions);

        SQLException failure = assertThrows(SQLException.class,
                () -> failingService.changeDetailQuantity(order.id(), detail.id(), 1));

        assertEquals("HY000", failure.getSQLState());
        assertEquals(1, orderDao.findDetailsByOrderId(order.id()).getFirst().quantity(),
                "The quantity update must roll back when a later statement fails");
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void concurrentRelativeIncrementsFromIndependentTransactionsDoNotLoseUpdates() throws Exception {
        OrderDetail detail = adminOrders.addFoodToOpenOrder(order.id(), regularFood.id(), 1);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<?> first = executor.submit(() -> {
                if (!start.await(5, TimeUnit.SECONDS)) throw new SQLException("Timed out waiting to start.");
                orderDao.changeDetailQuantity(order.id(), detail.id(), 1);
                return null;
            });
            Future<?> second = executor.submit(() -> {
                if (!start.await(5, TimeUnit.SECONDS)) throw new SQLException("Timed out waiting to start.");
                orderDao.changeDetailQuantity(order.id(), detail.id(), 1);
                return null;
            });
            start.countDown();
            first.get(12, TimeUnit.SECONDS);
            second.get(12, TimeUnit.SECONDS);
            assertEquals(3, orderDao.findDetailsByOrderId(order.id()).getFirst().quantity());
            assertEquals(new BigDecimal("370.35"), adminOrders.findSummaryByOrderId(order.id()).subtotal());
        } finally {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS), "Quantity workers must terminate promptly");
        }
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void concurrentAddAndRelativeQuantityChangeRemainConsistent() throws Exception {
        OrderDetail detail = adminOrders.addFoodToOpenOrder(order.id(), regularFood.id(), 1);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<?> change = executor.submit(() -> {
                if (!start.await(5, TimeUnit.SECONDS)) throw new SQLException("Timed out waiting to start.");
                orderDao.changeDetailQuantity(order.id(), detail.id(), 1);
                return null;
            });
            Future<?> add = executor.submit(() -> {
                if (!start.await(5, TimeUnit.SECONDS)) throw new SQLException("Timed out waiting to start.");
                orderDao.addFoodToOpenOrder(order.id(), regularFood.id(), 1);
                return null;
            });
            start.countDown();
            change.get(12, TimeUnit.SECONDS);
            add.get(12, TimeUnit.SECONDS);
            OrderDetail persisted = orderDao.findDetailsByOrderId(order.id()).getFirst();
            assertEquals(3, persisted.quantity());
            assertEquals(new BigDecimal("370.35"), adminOrders.findSummaryByOrderId(order.id()).subtotal());
        } finally {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS), "Order workers must terminate promptly");
        }
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void concurrentUpdatesToSeparateLinesKeepTheSubtotalConsistent() throws Exception {
        OrderDetail first = adminOrders.addFoodToOpenOrder(order.id(), regularFood.id(), 1);
        OrderDetail second = adminOrders.addFoodToOpenOrder(order.id(), inactivePromotionFood.id(), 1);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<?> updateFirst = executor.submit(() -> {
                if (!start.await(5, TimeUnit.SECONDS)) throw new SQLException("Timed out waiting to start.");
                orderDao.changeDetailQuantity(order.id(), first.id(), 1);
                return null;
            });
            Future<?> updateSecond = executor.submit(() -> {
                if (!start.await(5, TimeUnit.SECONDS)) throw new SQLException("Timed out waiting to start.");
                orderDao.changeDetailQuantity(order.id(), second.id(), 1);
                return null;
            });
            start.countDown();
            updateFirst.get(12, TimeUnit.SECONDS);
            updateSecond.get(12, TimeUnit.SECONDS);
            assertTrue(orderDao.findDetailsByOrderId(order.id()).stream().allMatch(row -> row.quantity() == 2));
            assertEquals(new BigDecimal("422.20"), adminOrders.findSummaryByOrderId(order.id()).subtotal());
        } finally {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS), "Order workers must terminate promptly");
        }
    }

    @Test
    @Timeout(value = 25, unit = TimeUnit.SECONDS)
    void concurrentUpdateAndDeleteCannotResurrectADeletedLine() throws Exception {
        OrderDetail stable = adminOrders.addFoodToOpenOrder(order.id(), regularFood.id(), 1);
        OrderDetail contested = adminOrders.addFoodToOpenOrder(order.id(), inactivePromotionFood.id(), 1);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<OrderDetailMutationResult> update = executor.submit(() -> {
                if (!start.await(5, TimeUnit.SECONDS)) throw new SQLException("Timed out waiting to start.");
                return orderDao.changeDetailQuantity(order.id(), contested.id(), 1);
            });
            Future<OrderDetailMutationResult> delete = executor.submit(() -> {
                if (!start.await(5, TimeUnit.SECONDS)) throw new SQLException("Timed out waiting to start.");
                return orderDao.deleteDetail(order.id(), contested.id());
            });
            start.countDown();
            OrderDetailMutationResult updateResult = update.get(12, TimeUnit.SECONDS);
            OrderDetailMutationResult deleteResult = delete.get(12, TimeUnit.SECONDS);
            assertTrue(updateResult.status() == OrderDetailMutationResult.Status.UPDATED
                            || updateResult.status() == OrderDetailMutationResult.Status.DETAIL_NOT_FOUND);
            assertEquals(OrderDetailMutationResult.Status.DELETED, deleteResult.status());
            List<OrderDetail> details = orderDao.findDetailsByOrderId(order.id());
            assertEquals(List.of(stable.id()), details.stream().map(OrderDetail::id).toList());
            assertEquals(new BigDecimal("123.45"), adminOrders.findSummaryByOrderId(order.id()).subtotal());
        } finally {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS), "Order workers must terminate promptly");
        }
    }

    private SessionManager login(String username, String password) throws Exception {
        SessionManager sessions = new SessionManager();
        new AuthenticationService(accounts, sessions, new PasswordHasher()).login(username, password);
        return sessions;
    }

    private void setFoodAvailableDirectly(long foodId, boolean available) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE foods SET is_available = ? WHERE id = ?")) {
            statement.setBoolean(1, available);
            statement.setLong(2, foodId);
            assertEquals(1, statement.executeUpdate());
        }
    }

    private long insertClosedOrder(String status) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO orders(table_id, created_by, status, opened_at, closed_at) "
                             + "VALUES(?, ?, ?, CURRENT_TIMESTAMP, ?)", Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, table.id());
            statement.setLong(2, adminSessions.requireSession().accountId());
            statement.setString(3, status);
            statement.setTimestamp(4, Timestamp.valueOf(LocalDateTime.now()));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Fixture order ID was not returned.");
                return keys.getLong(1);
            }
        }
    }

    private long insertNotedDetail() throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO order_details(order_id, food_id, food_name_snapshot, quantity, unit_price, note) "
                             + "VALUES(?, ?, ?, 1, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, order.id());
            statement.setLong(2, regularFood.id());
            statement.setString(3, regularFood.name());
            statement.setBigDecimal(4, regularFood.price());
            statement.setString(5, "Ít cay");
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Fixture detail ID was not returned.");
                return keys.getLong(1);
            }
        }
    }

    private long insertDetail(long orderId, Food food) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO order_details(order_id, food_id, food_name_snapshot, quantity, unit_price, note) "
                             + "VALUES(?, ?, ?, 1, ?, NULL)", Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, orderId);
            statement.setLong(2, food.id());
            statement.setString(3, food.name());
            statement.setBigDecimal(4, food.price());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Fixture detail ID was not returned.");
                return keys.getLong(1);
            }
        }
    }

    private void setTableActiveDirectly(boolean active) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE restaurant_tables SET is_active = ? WHERE id = ?")) {
            statement.setBoolean(1, active);
            statement.setLong(2, table.id());
            assertEquals(1, statement.executeUpdate());
        }
    }

    private static Connection failAfterDetailInsertReadBack(Connection delegate) {
        return proxy(Connection.class, delegate, (connection, method, arguments) -> {
            Object result = invoke(delegate, method, arguments);
            if ("prepareStatement".equals(method.getName()) && arguments != null && arguments.length > 0
                    && arguments[0] instanceof String sql
                    && sql.startsWith("SELECT id, order_id, food_id, food_name_snapshot, quantity, unit_price, note ")) {
                PreparedStatement statement = (PreparedStatement) result;
                return proxy(PreparedStatement.class, statement, (prepared, preparedMethod, preparedArgs) -> {
                    if ("executeQuery".equals(preparedMethod.getName())) {
                        throw new SQLException("Injected read-back failure after insert.", "HY000");
                    }
                    return invoke(prepared, preparedMethod, preparedArgs);
                });
            }
            return result;
        });
    }

    private static Connection failAfterOrderDetailReadBack(Connection delegate) {
        return proxy(Connection.class, delegate, (connection, method, arguments) -> {
            Object result = invoke(delegate, method, arguments);
            if ("prepareStatement".equals(method.getName()) && arguments != null && arguments.length > 0
                    && "SELECT id, order_id, food_id, food_name_snapshot, quantity, unit_price, note "
                    .concat("FROM order_details WHERE id = ?").equals(arguments[0])) {
                PreparedStatement statement = (PreparedStatement) result;
                return proxy(PreparedStatement.class, statement, (prepared, preparedMethod, preparedArgs) -> {
                    if ("executeQuery".equals(preparedMethod.getName())) {
                        throw new SQLException("Injected detail read-back failure after update.", "HY000");
                    }
                    return invoke(prepared, preparedMethod, preparedArgs);
                });
            }
            return result;
        });
    }

    private static Connection failAfterSecondComboInsert(Connection delegate) {
        java.util.concurrent.atomic.AtomicInteger inserts = new java.util.concurrent.atomic.AtomicInteger();
        return proxy(Connection.class, delegate, (connection, method, arguments) -> {
            Object result = invoke(delegate, method, arguments);
            if ("prepareStatement".equals(method.getName()) && arguments != null && arguments.length > 0
                    && arguments[0] instanceof String sql && sql.startsWith("INSERT INTO order_details(")) {
                PreparedStatement statement = (PreparedStatement) result;
                return proxy(PreparedStatement.class, statement, (prepared, preparedMethod, preparedArgs) -> {
                    Object executed = invoke(prepared, preparedMethod, preparedArgs);
                    if ("executeUpdate".equals(preparedMethod.getName()) && inserts.incrementAndGet() == 2)
                        throw new SQLException("Injected failure after second combo line write.", "HY000");
                    return executed;
                });
            }
            return result;
        });
    }

    private static Connection endSessionAfterFirstComboInsert(Connection delegate, SessionManager sessions,
            com.foodmanagement.security.UserSession session) {
        java.util.concurrent.atomic.AtomicBoolean invalidated = new java.util.concurrent.atomic.AtomicBoolean();
        return proxy(Connection.class, delegate, (connection, method, arguments) -> {
            Object result = invoke(delegate, method, arguments);
            if ("prepareStatement".equals(method.getName()) && arguments != null && arguments.length > 0
                    && arguments[0] instanceof String sql && sql.startsWith("INSERT INTO order_details(")) {
                PreparedStatement statement = (PreparedStatement) result;
                return proxy(PreparedStatement.class, statement, (prepared, preparedMethod, preparedArgs) -> {
                    Object executed = invoke(prepared, preparedMethod, preparedArgs);
                    if ("executeUpdate".equals(preparedMethod.getName()) && invalidated.compareAndSet(false, true))
                        sessions.endIfCurrent(session);
                    return executed;
                });
            }
            return result;
        });
    }

    private static <T> T proxy(Class<T> type, Object delegate, ProxyAction action) {
        Object instance = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (proxy, method, arguments) -> action.invoke(delegate, method, arguments));
        return type.cast(instance);
    }

    private static Object invoke(Object delegate, java.lang.reflect.Method method, Object[] arguments)
            throws Throwable {
        try {
            return method.invoke(delegate, arguments);
        } catch (InvocationTargetException exception) {
            throw exception.getCause();
        }
    }

    private void cleanupFixtures() throws SQLException {
        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try {
                List<Long> tableIds = ids(connection, "SELECT id FROM restaurant_tables "
                        + "WHERE LEFT(table_name, CHAR_LENGTH(?)) = ?", fixturePrefix);
                for (long tableId : tableIds) {
                    for (long orderId : ids(connection, "SELECT id FROM orders WHERE table_id = ?", tableId)) {
                        delete(connection, "DELETE FROM invoices WHERE order_id = ?", orderId);
                        delete(connection, "DELETE FROM order_details WHERE order_id = ?", orderId);
                        delete(connection, "DELETE FROM orders WHERE id = ?", orderId);
                    }
                    delete(connection, "DELETE FROM restaurant_tables WHERE id = ?", tableId);
                }
                for (long foodId : idsByPrefix(connection, "foods", "name")) {
                    delete(connection, "DELETE FROM foods WHERE id = ?", foodId);
                }
                for (long promotionId : idsByPrefix(connection, "promotions", "name")) {
                    delete(connection, "DELETE FROM promotions WHERE id = ?", promotionId);
                }
                for (long categoryId : idsByPrefix(connection, "categories", "name")) {
                    delete(connection, "DELETE FROM categories WHERE id = ?", categoryId);
                }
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

    private List<Long> idsByPrefix(Connection connection, String tableName, String nameColumn) throws SQLException {
        String sql = "SELECT id FROM " + tableName + " WHERE LEFT(" + nameColumn
                + ", CHAR_LENGTH(?)) = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, fixturePrefix);
            statement.setString(2, fixturePrefix);
            try (ResultSet result = statement.executeQuery()) {
                List<Long> ids = new ArrayList<>();
                while (result.next()) ids.add(result.getLong(1));
                return ids;
            }
        }
    }

    private static List<Long> ids(Connection connection, String sql, long value) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, value);
            try (ResultSet result = statement.executeQuery()) {
                List<Long> ids = new ArrayList<>();
                while (result.next()) ids.add(result.getLong(1));
                return ids;
            }
        }
    }

    private List<Long> ids(Connection connection, String sql, String prefix) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, prefix);
            statement.setString(2, prefix);
            try (ResultSet result = statement.executeQuery()) {
                List<Long> ids = new ArrayList<>();
                while (result.next()) ids.add(result.getLong(1));
                return ids;
            }
        }
    }

    private static void delete(Connection connection, String sql, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.executeUpdate();
        }
    }

    private static long count(String sql, long value) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, value);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) throw new SQLException("Count query returned no row.");
                return result.getLong(1);
            }
        }
    }

    private Baseline snapshot() throws SQLException {
        String sql = "SELECT (SELECT COUNT(*) FROM restaurant_tables) AS tables_count, "
                + "(SELECT COUNT(*) FROM categories) AS categories_count, "
                + "(SELECT COUNT(*) FROM foods) AS foods_count, "
                + "(SELECT COUNT(*) FROM promotions) AS promotions_count, "
                + "(SELECT COUNT(*) FROM orders WHERE status = 'OPEN') AS open_count, "
                + "(SELECT COUNT(*) FROM orders WHERE status = 'PAID') AS paid_count, "
                + "(SELECT COUNT(*) FROM orders WHERE status = 'CANCELLED') AS cancelled_count, "
                + "(SELECT COUNT(*) FROM order_details) AS details_count, "
                + "(SELECT COUNT(*) FROM invoices) AS invoices_count, "
                + "(SELECT COALESCE(SUM(unit_price * quantity), 0) FROM order_details) AS detail_value, "
                + "(SELECT COALESCE(SUM(d.unit_price * d.quantity), 0) FROM order_details d "
                + "JOIN orders o ON o.id = d.order_id WHERE o.status = 'OPEN') AS open_detail_value, "
                + "(SELECT COALESCE(SUM(subtotal), 0) FROM invoices) AS invoice_subtotal, "
                + "(SELECT COALESCE(SUM(discount_amount), 0) FROM invoices) AS invoice_discount, "
                + "(SELECT COALESCE(SUM(total_amount), 0) FROM invoices) AS invoice_total";
        try (Connection connection = DatabaseConnection.open()) {
            connection.setReadOnly(true);
            try (PreparedStatement statement = connection.prepareStatement(sql);
                 ResultSet result = statement.executeQuery()) {
                if (!result.next()) throw new SQLException("Baseline query returned no row.");
                return new Baseline(result.getInt("tables_count"), result.getInt("categories_count"),
                        result.getInt("foods_count"), result.getInt("promotions_count"),
                        result.getInt("open_count"), result.getInt("paid_count"),
                        result.getInt("cancelled_count"), result.getInt("details_count"),
                        result.getInt("invoices_count"), result.getBigDecimal("detail_value"),
                        result.getBigDecimal("open_detail_value"), result.getBigDecimal("invoice_subtotal"),
                        result.getBigDecimal("invoice_discount"), result.getBigDecimal("invoice_total"));
            }
        }
    }

    @FunctionalInterface
    private interface ProxyAction {
        Object invoke(Object delegate, java.lang.reflect.Method method, Object[] arguments) throws Throwable;
    }

    private record Baseline(int tables, int categories, int foods, int promotions,
                            int openOrders, int paidOrders, int cancelledOrders,
                            int orderDetails, int invoices, BigDecimal detailValue, BigDecimal openDetailValue,
                            BigDecimal invoiceSubtotal, BigDecimal invoiceDiscount, BigDecimal invoiceTotal) { }
}
