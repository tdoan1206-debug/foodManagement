package com.foodmanagement.ui;

import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.dao.CategoryDao;
import com.foodmanagement.dao.FoodDao;
import com.foodmanagement.dao.OrderDao;
import com.foodmanagement.dao.PromotionDao;
import com.foodmanagement.dao.RestaurantTableDao;
import com.foodmanagement.dao.UserAccountDao;
import com.foodmanagement.model.Food;
import com.foodmanagement.model.OrderDetail;
import com.foodmanagement.model.SalesMenuItem;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.service.AccountManagementService;
import com.foodmanagement.service.AuthenticationService;
import com.foodmanagement.service.CategoryService;
import com.foodmanagement.service.FoodService;
import com.foodmanagement.service.OrderService;
import com.foodmanagement.service.PromotionService;
import com.foodmanagement.service.RestaurantTableService;
import com.foodmanagement.ui.controller.SalesController;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListView;
import javafx.scene.control.Label;
import javafx.scene.control.DialogPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** JavaFX sales flow with a real MySQL fixture and persisted order details. */
@EnabledIfSystemProperty(named = "foodmanagement.integrationTest", matches = "true")
class SalesUiIntegrationTest {
    private final UserAccountDao accountDao = new UserAccountDao();
    private final CategoryDao categoryDao = new CategoryDao();
    private final FoodDao foodDao = new FoodDao();
    private final PromotionDao promotionDao = new PromotionDao();
    private final RestaurantTableDao tableDao = new RestaurantTableDao();
    private final OrderDao orderDao = new OrderDao();

    private String prefix;
    private Snapshot baseline;
    private long tableId;
    private long currentPromotionId;
    private Food food;

    @BeforeAll
    static void startJavaFx() throws Exception {
        CountDownLatch ready = new CountDownLatch(1);
        Platform.startup(() -> {
            Platform.setImplicitExit(false);
            ready.countDown();
        });
        assertTrue(ready.await(10, TimeUnit.SECONDS), "JavaFX toolkit did not start");
    }

    @AfterAll
    static void stopJavaFx() {
        Platform.exit();
    }

    @BeforeEach
    void createSalesFixture() throws Exception {
        Assumptions.assumeTrue(Files.isRegularFile(Path.of("database.properties")),
                "NOT TESTED: configure local database.properties");
        baseline = snapshot();
        prefix = "testday6pos_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12) + "_";

        SessionManager adminSessions = login("admin", "Demo@123");
        long categoryId = categoryDao.create(prefix + "category", "POS UI fixture");
        LocalDateTime now = LocalDateTime.now().withNano(0);
        long expiredPromotionId = promotionDao.create(prefix + "expired_promotion", new BigDecimal("25.00"),
                now.minusDays(4), now.minusDays(3), true);
        currentPromotionId = promotionDao.create(prefix + "current_promotion", new BigDecimal("12.50"),
                now.minusDays(1), now.plusDays(1), true);
        food = foodDao.create(prefix + "food", categoryId, expiredPromotionId,
                new BigDecimal("123.45"), "Real MySQL menu item", null, true);
        var tableService = new RestaurantTableService(tableDao, accountDao, adminSessions);
        tableId = tableService.create(prefix + "table", 4, "POS UI integration fixture").id();
    }

    @AfterEach
    void closeStagesAndRestoreFixtureBaseline() throws Exception {
        fx(() -> {
            for (Window window : new ArrayList<>(Window.getWindows())) {
                if (window instanceof Stage stage) stage.close();
            }
            return null;
        });
        if (prefix == null) return;
        cleanupFixture();
        assertEquals(baseline, snapshot(), "POS UI fixture cleanup must preserve the live DB counts and money totals");
    }

    @Test
    @Timeout(value = 60, unit = TimeUnit.SECONDS)
    void adminSearchesAddsAndReopensPersistedOrderAtSupportedWindowSizes() throws Exception {
        UiFixture ui = launch(RoleCode.ADMIN);
        awaitSalesView(ui);
        fx(() -> {
            assertTrue(((ToggleButton) ui.shell().lookup("#salesNavButton")).isVisible());
            assertTrue(((ToggleButton) ui.shell().lookup("#salesNavButton")).isSelected());
            return null;
        });
        openFixtureTable(ui);
        searchFixtureFood(ui);
        assertEquals(1, fx(() -> ((ListView<?>) salesView(ui).lookup("#menuList")).getItems().size()));
        fx(() -> {
            ComboBox categoryFilter = (ComboBox) salesView(ui).lookup("#categoryFilter");
            Object fixtureCategory = categoryFilter.getItems().stream()
                    .filter(item -> item.toString().equals(prefix + "category")).findFirst().orElseThrow();
            categoryFilter.setValue(fixtureCategory);
            return null;
        });
        assertEquals(1, fx(() -> ((ListView<?>) salesView(ui).lookup("#menuList")).getItems().size()));

        addOne(ui);
        addOne(ui);
        awaitFxCondition(() -> fx(() -> ((ListView<OrderDetail>) salesView(ui).lookup("#detailsList"))
                .getItems().size() == 1
                && ((ListView<OrderDetail>) salesView(ui).lookup("#detailsList")).getItems().getFirst().quantity() == 2),
                "Two calls did not appear as the persisted quantity");
        assertTrue(fx(() -> text(salesView(ui), "#subtotalLabel")).contains("246"));
        captureAt(ui.stage(), 1000, 640, "sales-1000.png");
        captureAt(ui.stage(), 1280, 720, "sales-1280.png");

        SessionManager adminSessions = login("admin", "Demo@123");
        new FoodService(foodDao, categoryDao, promotionDao, accountDao, adminSessions).stopSelling(food.id());
        fx(() -> {
            ((Button) salesView(ui).lookup("#addFoodButton")).fire();
            return null;
        });
        awaitFxCondition(() -> fx(() -> text(salesView(ui), "#orderMessageLabel").contains("ngừng kinh doanh")),
                "The UI did not display the stale-menu business failure");
        assertEquals(2, fx(() -> ((ListView<OrderDetail>) salesView(ui).lookup("#detailsList"))
                .getItems().getFirst().quantity()), "A failed add must preserve the displayed persisted order");

        fx(() -> {
            ((Button) salesView(ui).lookup("#backToTablesButton")).fire();
            return null;
        });
        awaitFxCondition(() -> fx(() -> ui.shell().lookup("#openSalesTable-" + tableId) != null),
                "Back to tables did not return to the live table board");
        fx(() -> {
            ((Button) ui.shell().lookup("#openSalesTable-" + tableId)).fire();
            return null;
        });
        awaitFxCondition(() -> fx(() -> ((ListView<OrderDetail>) salesView(ui).lookup("#detailsList"))
                .getItems().size() == 1
                && ((ListView<OrderDetail>) salesView(ui).lookup("#detailsList")).getItems().getFirst().quantity() == 2),
                "Reopening the occupied table did not reload its order from MySQL");
        assertEquals(1, countOrderDetailsForFixture());
    }

    @Test
    @Timeout(value = 45, unit = TimeUnit.SECONDS)
    void staffCanOpenSalesAndPersistAnOrderWithoutManagementNavigation() throws Exception {
        UiFixture ui = launch(RoleCode.STAFF);
        awaitSalesView(ui);
        fx(() -> {
            assertTrue(((ToggleButton) ui.shell().lookup("#salesNavButton")).isVisible());
            assertFalse(((ToggleButton) ui.shell().lookup("#foodsNavButton")).isVisible());
            assertFalse(((ToggleButton) ui.shell().lookup("#categoriesNavButton")).isVisible());
            assertTrue(((ToggleButton) ui.shell().lookup("#tablesNavButton")).isVisible());
            return null;
        });
        openFixtureTable(ui);
        searchFixtureFood(ui);
        addOne(ui);
        awaitFxCondition(() -> fx(() -> ((ListView<?>) salesView(ui).lookup("#detailsList"))
                .getItems().size() == 1), "STAFF call did not load the saved order detail");
        assertEquals(1, countOrderDetailsForFixture());
        OrderDetail detail = fx(() -> ((ListView<OrderDetail>) salesView(ui).lookup("#detailsList"))
                .getItems().getFirst());
        fx(() -> {
            ((Button) salesView(ui).lookup("#increaseOrderDetail-" + detail.id())).fire();
            return null;
        });
        awaitFxCondition(() -> fx(() -> ((ListView<OrderDetail>) salesView(ui).lookup("#detailsList"))
                .getItems().getFirst().quantity() == 2), "STAFF quantity update did not persist");
        assertTrue(fx(() -> text(salesView(ui), "#subtotalLabel")).contains("246"));
    }

    @Test
    @Timeout(value = 60, unit = TimeUnit.SECONDS)
    void showsCurrentPromotionSavingsAndRefreshesWhenItIsDisabled() throws Exception {
        foodDao.update(food.id(), food.name(), food.categoryId(), currentPromotionId, food.price(),
                food.description(), food.imagePath(), true);
        UiFixture ui = launch(RoleCode.STAFF);
        awaitSalesView(ui);
        openFixtureTable(ui);
        searchFixtureFood(ui);
        SalesMenuItem menuItem = fx(() -> (SalesMenuItem) ((ListView<?>) salesView(ui)
                .lookup("#menuList")).getItems().getFirst());
        assertEquals(currentPromotionId, menuItem.promotion().id());

        addOne(ui);
        awaitFxCondition(() -> fx(() -> text(salesView(ui), "#discountLabel").contains("15,43")
                && text(salesView(ui), "#totalLabel").contains("108,02")),
                "POS did not display the backend-calculated discount and total");
        awaitFxCondition(() -> fx(() -> salesView(ui).lookup(".sales-detail-offer") != null),
                "The order line did not display its promotion and savings");

        assertTrue(promotionDao.setActive(currentPromotionId, false));
        fx(() -> {
            ((Button) salesView(ui).lookup("#refreshOrderButton")).fire();
            return null;
        });
        awaitFxCondition(() -> fx(() -> text(salesView(ui), "#discountLabel").equals("0 ₫")
                && text(salesView(ui), "#totalLabel").contains("123,45")),
                "Refreshing an OPEN order did not recalculate the disabled promotion");
    }

    @Test
    @Timeout(value = 60, unit = TimeUnit.SECONDS)
    void adminCanUpdateNotesQuantitiesAndDeleteTheLastLineWithoutClosingTheOrder() throws Exception {
        UiFixture ui = launch(RoleCode.ADMIN);
        awaitSalesView(ui);
        openFixtureTable(ui);
        searchFixtureFood(ui);
        addOne(ui);
        OrderDetail initial = fx(() -> ((ListView<OrderDetail>) salesView(ui).lookup("#detailsList"))
                .getItems().getFirst());

        fx(() -> {
            ((Button) salesView(ui).lookup("#increaseOrderDetail-" + initial.id())).fire();
            return null;
        });
        awaitFxCondition(() -> fx(() -> ((ListView<OrderDetail>) salesView(ui).lookup("#detailsList"))
                .getItems().getFirst().quantity() == 2), "Increase was not reloaded from MySQL");
        assertTrue(fx(() -> text(salesView(ui), "#subtotalLabel")).contains("246"));

        OrderDetail increased = fx(() -> ((ListView<OrderDetail>) salesView(ui).lookup("#detailsList"))
                .getItems().getFirst());
        fx(() -> {
            ((Button) salesView(ui).lookup("#decreaseOrderDetail-" + increased.id())).fire();
            return null;
        });
        awaitFxCondition(() -> fx(() -> ((ListView<OrderDetail>) salesView(ui).lookup("#detailsList"))
                .getItems().getFirst().quantity() == 1), "Decrease was not reloaded from MySQL");
        assertTrue(fx(() -> text(salesView(ui), "#subtotalLabel")).contains("123"));

        OrderDetail lineAfterQuantity = fx(() -> ((ListView<OrderDetail>) salesView(ui).lookup("#detailsList"))
                .getItems().getFirst());
        fx(() -> {
            Platform.runLater(() -> {
                DialogWindow editor = awaitDialogWindow("#orderDetailNoteEditor");
                TextArea area = (TextArea) editor.root().lookup("#orderDetailNoteEditor");
                area.setText("  ít cay, không hành 🌶️  ");
                ((Button) editor.root().lookup("#saveOrderDetailNoteButton")).fire();
            });
            ((Button) salesView(ui).lookup("#editOrderDetailNote-" + lineAfterQuantity.id())).fire();
            return null;
        });
        awaitFxCondition(() -> fx(() -> "ít cay, không hành 🌶️".equals(
                ((ListView<OrderDetail>) salesView(ui).lookup("#detailsList")).getItems().getFirst().note())),
                "Unicode note did not persist or display");
        assertEquals("ít cay, không hành 🌶️", readFixtureNote());

        OrderDetail lineBeforeDelete = fx(() -> ((ListView<OrderDetail>) salesView(ui).lookup("#detailsList"))
                .getItems().getFirst());
        fx(() -> {
            Platform.runLater(() -> {
                DialogWindow confirm = awaitDialogWindow("#deleteOrderDetailConfirm");
                ((Button) confirm.root().lookupButton(ButtonType.CANCEL)).fire();
            });
            ((Button) salesView(ui).lookup("#deleteOrderDetail-" + lineBeforeDelete.id())).fire();
            return null;
        });
        assertEquals(1, countOrderDetailsForFixture(), "Canceling confirmation must preserve the line");

        fx(() -> {
            Platform.runLater(() -> {
                DialogWindow confirm = awaitDialogWindow("#deleteOrderDetailConfirm");
                ((Button) confirm.root().lookupButton(ButtonType.OK)).fire();
            });
            ((Button) salesView(ui).lookup("#deleteOrderDetail-" + lineBeforeDelete.id())).fire();
            return null;
        });
        awaitFxCondition(() -> fx(() -> ((ListView<OrderDetail>) salesView(ui).lookup("#detailsList"))
                .getItems().isEmpty()), "Deleting the last detail did not render the empty order state");
        assertEquals("0 ₫", fx(() -> text(salesView(ui), "#subtotalLabel")));
        assertEquals(0, countOrderDetailsForFixture());
        assertTrue(orderOpenForFixture(), "Deleting the last line must leave the OPEN order intact");
        assertEquals("OCCUPIED", tableStatusForFixture(), "An empty OPEN order keeps the table occupied");

        fx(() -> {
            ((Button) salesView(ui).lookup("#backToTablesButton")).fire();
            return null;
        });
        awaitFxCondition(() -> fx(() -> ui.shell().lookup("#openSalesTable-" + tableId) != null),
                "Back to tables did not return to the live board");
        fx(() -> {
            ((Button) ui.shell().lookup("#openSalesTable-" + tableId)).fire();
            return null;
        });
        awaitFxCondition(() -> fx(() -> ((ListView<OrderDetail>) salesView(ui).lookup("#detailsList"))
                .getItems().isEmpty()), "Reopening the occupied table did not retain the empty OPEN order");
    }

    private UiFixture launch(RoleCode role) throws Exception {
        SessionManager sessions = login(role == RoleCode.ADMIN ? "admin" : "nhanvien1", "Demo@123");
        return fx(() -> {
            PasswordHasher passwords = new PasswordHasher();
            AuthenticationService authentication = new AuthenticationService(accountDao, sessions, passwords);
            AccountManagementService accountManagement = new AccountManagementService(accountDao, sessions, passwords);
            CategoryService categories = new CategoryService(categoryDao, accountDao, sessions);
            FoodService foods = new FoodService(foodDao, categoryDao, promotionDao, accountDao, sessions);
            PromotionService promotions = new PromotionService(promotionDao, accountDao, sessions);
            RestaurantTableService tables = new RestaurantTableService(tableDao, accountDao, sessions);
            OrderService orders = new OrderService(orderDao, accountDao, sessions);
            Stage stage = new Stage();
            AppNavigator navigator = new AppNavigator(stage);
            navigator.setControllerFactory(new AppControllerFactory(authentication, accountManagement,
                    categories, foods, promotions, tables, orders, sessions, navigator));
            navigator.showApplication();
            Parent shell = stage.getScene().getRoot();
            ((ToggleButton) shell.lookup("#salesNavButton")).fire();
            stage.setWidth(1120);
            stage.setHeight(720);
            return new UiFixture(stage, navigator, shell);
        });
    }

    private void awaitSalesView(UiFixture ui) throws Exception {
        awaitFxCondition(() -> fx(() -> text(ui.shell(), "#sectionTitle").equals("Bán hàng")),
                "Bán hàng navigation did not load; title=" + fx(() -> text(ui.shell(), "#sectionTitle"))
                        + ", viewRoot=" + fx(() -> ui.shell().lookup("#viewRoot")));
        assertNotNull(fx(() -> ui.shell().lookup("#viewRoot")), "Sales content should be installed by navigation");
        awaitFxCondition(() -> fx(() -> ui.shell().lookup("#openSalesTable-" + tableId) != null),
                "The real table list did not load");
    }

    private void openFixtureTable(UiFixture ui) throws Exception {
        fx(() -> {
            Button open = (Button) ui.shell().lookup("#openSalesTable-" + tableId);
            assertNotNull(open);
            assertEquals("Bắt đầu phục vụ", open.getText());
            open.fire();
            return null;
        });
        awaitFxCondition(() -> fx(() -> salesView(ui).lookup("#orderCodeLabel") != null
                && text(salesView(ui), "#orderCodeLabel").startsWith("Đơn #")
                && ((ListView<?>) salesView(ui).lookup("#menuList")).getItems().stream()
                .anyMatch(item -> item instanceof SalesMenuItem)), "The POS order and menu did not load");
    }

    private void searchFixtureFood(UiFixture ui) throws Exception {
        fx(() -> {
            ((TextField) salesView(ui).lookup("#menuSearchField")).setText(food.name());
            return null;
        });
        awaitFxCondition(() -> fx(() -> ((ListView<?>) salesView(ui).lookup("#menuList"))
                .getItems().size() == 1), "Menu search did not isolate the real fixture food");
        assertEquals(food.name(), fx(() -> ((SalesMenuItem) ((ListView<?>) salesView(ui)
                .lookup("#menuList")).getItems().getFirst()).food().name()));
    }

    private void addOne(UiFixture ui) throws Exception {
        int previousQuantity = fx(() -> ((ListView<OrderDetail>) salesView(ui).lookup("#detailsList"))
                .getItems().stream().mapToInt(OrderDetail::quantity).sum());
        fx(() -> {
            Button add = (Button) salesView(ui).lookup("#addFoodButton");
            assertNotNull(add, "Filtered menu row should expose its active add control");
            assertFalse(add.isDisabled());
            add.fire();
            return null;
        });
        awaitFxCondition(() -> fx(() -> ((ListView<OrderDetail>) salesView(ui).lookup("#detailsList"))
                .getItems().stream().mapToInt(OrderDetail::quantity).sum() == previousQuantity + 1),
                "Added food was not reloaded into the order list");
    }

    private static Parent salesView(UiFixture ui) {
        return (Parent) ui.shell().lookup("#viewRoot");
    }

    private static String text(Parent root, String selector) {
        return ((Label) root.lookup(selector)).getText();
    }

    private static void awaitFxCondition(Callable<Boolean> condition, String message) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(12);
        while (System.nanoTime() < deadline) {
            if (condition.call()) return;
            Thread.sleep(50);
        }
        assertTrue(condition.call(), message);
    }

    private static <T> T fx(Callable<T> action) throws Exception {
        if (Platform.isFxApplicationThread()) return action.call();
        var result = new java.util.concurrent.CompletableFuture<T>();
        Platform.runLater(() -> {
            try {
                result.complete(action.call());
            } catch (Throwable failure) {
                result.completeExceptionally(failure);
            }
        });
        try {
            return result.get(12, TimeUnit.SECONDS);
        } catch (java.util.concurrent.ExecutionException failure) {
            if (failure.getCause() instanceof Exception exception) throw exception;
            if (failure.getCause() instanceof Error error) throw error;
            throw new RuntimeException(failure.getCause());
        }
    }

    private static void captureAt(Stage stage, int width, int height, String fileName) throws Exception {
        fx(() -> {
            stage.setWidth(width);
            stage.setHeight(height);
            stage.getScene().getRoot().applyCss();
            stage.getScene().getRoot().layout();
            WritableImage image = stage.getScene().getRoot().snapshot(null, null);
            Path directory = Path.of("target", "ui-review");
            Files.createDirectories(directory);
            BufferedImage buffered = new BufferedImage((int) image.getWidth(), (int) image.getHeight(),
                    BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < (int) image.getHeight(); y++) {
                for (int x = 0; x < (int) image.getWidth(); x++) {
                    buffered.setRGB(x, y, image.getPixelReader().getArgb(x, y));
                }
            }
            ImageIO.write(buffered, "png", directory.resolve(fileName).toFile());
            return null;
        });
    }

    private long countOrderDetailsForFixture() throws SQLException {
        String sql = "SELECT COUNT(*) FROM order_details d JOIN orders o ON o.id = d.order_id "
                + "JOIN restaurant_tables t ON t.id = o.table_id "
                + "WHERE LEFT(t.table_name, CHAR_LENGTH(?)) = ?";
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, prefix);
            statement.setString(2, prefix);
            try (ResultSet result = statement.executeQuery()) {
                assertTrue(result.next());
                return result.getLong(1);
            }
        }
    }

    private String readFixtureNote() throws SQLException {
        String sql = "SELECT d.note FROM order_details d JOIN orders o ON o.id = d.order_id "
                + "JOIN restaurant_tables t ON t.id = o.table_id WHERE t.id = ?";
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, tableId);
            try (ResultSet result = statement.executeQuery()) {
                assertTrue(result.next());
                return result.getString(1);
            }
        }
    }

    private boolean orderOpenForFixture() throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT 1 FROM orders WHERE table_id = ? AND status = 'OPEN'")) {
            statement.setLong(1, tableId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    private String tableStatusForFixture() throws SQLException {
        String sql = "SELECT CASE WHEN EXISTS (SELECT 1 FROM orders WHERE table_id = t.id AND status = 'OPEN') "
                + "THEN 'OCCUPIED' WHEN t.is_active THEN 'AVAILABLE' ELSE 'INACTIVE' END "
                + "FROM restaurant_tables t WHERE t.id = ?";
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, tableId);
            try (ResultSet result = statement.executeQuery()) {
                assertTrue(result.next());
                return result.getString(1);
            }
        }
    }

    private SessionManager login(String username, String password) throws Exception {
        SessionManager sessions = new SessionManager();
        new AuthenticationService(accountDao, sessions, new PasswordHasher()).login(username, password);
        return sessions;
    }

    private void cleanupFixture() throws SQLException {
        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try {
                List<Long> tableIds = ids(connection, "SELECT id FROM restaurant_tables WHERE LEFT(table_name, "
                        + "CHAR_LENGTH(?)) = ?");
                for (long id : tableIds) {
                    List<Long> orderIds = idsForTable(connection, id);
                    for (long orderId : orderIds) {
                        delete(connection, "DELETE FROM invoices WHERE order_id = ?", orderId);
                        delete(connection, "DELETE FROM order_details WHERE order_id = ?", orderId);
                        delete(connection, "DELETE FROM orders WHERE id = ?", orderId);
                    }
                    delete(connection, "DELETE FROM restaurant_tables WHERE id = ?", id);
                }
                for (long id : ids(connection, "SELECT id FROM foods WHERE LEFT(name, CHAR_LENGTH(?)) = ?")) {
                    delete(connection, "DELETE FROM foods WHERE id = ?", id);
                }
                for (long id : ids(connection, "SELECT id FROM promotions WHERE LEFT(name, CHAR_LENGTH(?)) = ?")) {
                    delete(connection, "DELETE FROM promotions WHERE id = ?", id);
                }
                for (long id : ids(connection, "SELECT id FROM categories WHERE LEFT(name, CHAR_LENGTH(?)) = ?")) {
                    delete(connection, "DELETE FROM categories WHERE id = ?", id);
                }
                connection.commit();
            } catch (SQLException | RuntimeException exception) {
                connection.rollback();
                throw exception;
            }
        }
    }

    private List<Long> idsForTable(Connection connection, long table) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT id FROM orders WHERE table_id = ?")) {
            statement.setLong(1, table);
            try (ResultSet result = statement.executeQuery()) {
                List<Long> ids = new ArrayList<>();
                while (result.next()) ids.add(result.getLong(1));
                return ids;
            }
        }
    }

    private List<Long> ids(Connection connection, String sql) throws SQLException {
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

    private Snapshot snapshot() throws SQLException {
        String sql = "SELECT (SELECT COUNT(*) FROM restaurant_tables), (SELECT COUNT(*) FROM categories), "
                + "(SELECT COUNT(*) FROM foods), (SELECT COUNT(*) FROM promotions), "
                + "(SELECT COUNT(*) FROM orders WHERE status = 'OPEN'), "
                + "(SELECT COUNT(*) FROM orders WHERE status = 'PAID'), "
                + "(SELECT COUNT(*) FROM orders WHERE status = 'CANCELLED'), "
                 + "(SELECT COUNT(*) FROM order_details), (SELECT COUNT(*) FROM invoices), "
                 + "(SELECT COALESCE(SUM(unit_price * quantity), 0) FROM order_details), "
                 + "(SELECT COALESCE(SUM(d.unit_price * d.quantity), 0) FROM order_details d "
                 + "JOIN orders o ON o.id = d.order_id WHERE o.status = 'OPEN'), "
                 + "(SELECT COALESCE(SUM(subtotal), 0) FROM invoices), "
                 + "(SELECT COALESCE(SUM(discount_amount), 0) FROM invoices), "
                 + "(SELECT COALESCE(SUM(total_amount), 0) FROM invoices)";
        try (Connection connection = DatabaseConnection.open()) {
            connection.setReadOnly(true);
            try (PreparedStatement statement = connection.prepareStatement(sql);
                 ResultSet result = statement.executeQuery()) {
                if (!result.next()) throw new SQLException("Baseline query returned no row.");
                return new Snapshot(result.getInt(1), result.getInt(2), result.getInt(3), result.getInt(4),
                        result.getInt(5), result.getInt(6), result.getInt(7), result.getInt(8), result.getInt(9),
                        result.getBigDecimal(10), result.getBigDecimal(11), result.getBigDecimal(12),
                        result.getBigDecimal(13), result.getBigDecimal(14));
            }
        }
    }

    private record UiFixture(Stage stage, AppNavigator navigator, Parent shell) { }
    private record Snapshot(int tables, int categories, int foods, int promotions,
                            int openOrders, int paidOrders, int cancelledOrders,
                            int details, int invoices, BigDecimal detailValue, BigDecimal openDetailValue,
                            BigDecimal invoiceSubtotal, BigDecimal invoiceDiscount, BigDecimal invoiceTotal) { }
    private record DialogWindow(Window window, DialogPane root) { }

    private static DialogWindow awaitDialogWindow(String rootId) {
        return Window.getWindows().stream().filter(Window::isShowing)
                .filter(window -> window.getScene() != null
                        && window.getScene().getRoot() instanceof DialogPane pane
                        && (rootId.equals(pane.getId()) || pane.lookup(rootId) != null))
                .map(window -> new DialogWindow(window, (DialogPane) window.getScene().getRoot()))
                .findFirst().orElseThrow(() -> new AssertionError("Dialog not visible: " + rootId));
    }
}
