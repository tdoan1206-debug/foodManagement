package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.model.Food;
import com.foodmanagement.model.FoodOrder;
import com.foodmanagement.model.OrderDetail;
import com.foodmanagement.model.OrderPricingSnapshot;
import com.foodmanagement.model.OrderSummary;
import com.foodmanagement.model.Promotion;
import com.foodmanagement.model.OrderStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** JDBC implementation for transactional order opening, reading, and sales-line updates. */
public final class OrderDao implements OrderRepository {
    private static final String SELECT_ORDER = "SELECT id, table_id, created_by, status, opened_at, closed_at "
            + "FROM orders ";
    private final OrderConnectionProvider connections;

    public OrderDao() {
        this(DatabaseConnection::open);
    }

    OrderDao(OrderConnectionProvider connections) {
        this.connections = java.util.Objects.requireNonNull(connections);
    }

    @Override
    public Optional<FoodOrder> findById(long orderId) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(SELECT_ORDER + "WHERE id = ?")) {
            statement.setLong(1, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapOrder(resultSet)) : Optional.empty();
            }
        }
    }

    @Override
    public Optional<FoodOrder> findOpenByTableId(long tableId) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(SELECT_ORDER
                     + "WHERE table_id = ? AND status = 'OPEN' ORDER BY id LIMIT 2")) {
            statement.setLong(1, tableId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) return Optional.empty();
                FoodOrder order = mapOrder(resultSet);
                if (resultSet.next()) throw multipleOpenOrders();
                return Optional.of(order);
            }
        }
    }

    @Override
    public boolean hasOpenOrder(long tableId) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT 1 FROM orders WHERE table_id = ? AND status = 'OPEN' LIMIT 1")) {
            statement.setLong(1, tableId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    @Override
    public List<OrderDetail> findDetailsByOrderId(long orderId) throws SQLException {
        String sql = "SELECT id, order_id, food_id, food_name_snapshot, quantity, unit_price, note "
                + "FROM order_details WHERE order_id = ? ORDER BY id";
        List<OrderDetail> details = new ArrayList<>();
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    details.add(new OrderDetail(resultSet.getLong("id"), resultSet.getLong("order_id"),
                            resultSet.getLong("food_id"), resultSet.getString("food_name_snapshot"),
                            resultSet.getInt("quantity"), resultSet.getBigDecimal("unit_price"),
                            resultSet.getString("note")));
                }
            }
        }
        return List.copyOf(details);
    }

    @Override
    public OrderPricingSnapshot findPricingSnapshotByOrderId(long orderId) throws SQLException {
        try (Connection connection = connections.open()) {
            return readPricingSnapshot(connection, orderId);
        }
    }

    /** Reads pricing through the caller's connection; payment uses this inside its own transaction. */
    static OrderPricingSnapshot readPricingSnapshot(Connection connection, long orderId) throws SQLException {
        String sql = "SELECT o.id AS order_id, o.table_id, o.created_by, o.status, o.opened_at, o.closed_at, "
                + "d.id AS detail_id, d.food_id, d.food_name_snapshot, d.quantity, d.unit_price, d.note, "
                + "f.promotion_id AS linked_promotion_id, p.id AS promotion_row_id, p.name AS promotion_name, "
                + "p.discount_percent AS promotion_discount_percent, p.starts_at AS promotion_starts_at, "
                + "p.ends_at AS promotion_ends_at, p.is_active AS promotion_active, "
                + "CURRENT_TIMESTAMP AS reference_time "
                + "FROM orders o LEFT JOIN order_details d ON d.order_id = o.id "
                + "LEFT JOIN foods f ON f.id = d.food_id LEFT JOIN promotions p ON p.id = f.promotion_id "
                + "WHERE o.id = ? ORDER BY d.id";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) return null;
                FoodOrder order = new FoodOrder(resultSet.getLong("order_id"), resultSet.getLong("table_id"),
                        resultSet.getLong("created_by"), OrderStatus.valueOf(resultSet.getString("status")),
                        localDateTime(resultSet.getTimestamp("opened_at")),
                        localDateTime(resultSet.getTimestamp("closed_at")));
                List<OrderPricingSnapshot.Line> lines = new ArrayList<>();
                java.time.LocalDateTime referenceTime = localDateTime(resultSet.getTimestamp("reference_time"));
                do {
                    long detailId = resultSet.getLong("detail_id");
                    if (!resultSet.wasNull()) {
                        OrderDetail detail = new OrderDetail(detailId, orderId, resultSet.getLong("food_id"),
                                resultSet.getString("food_name_snapshot"), resultSet.getInt("quantity"),
                                resultSet.getBigDecimal("unit_price"), resultSet.getString("note"));
                        long linkedValue = resultSet.getLong("linked_promotion_id");
                        Long linkedPromotionId = resultSet.wasNull() ? null : linkedValue;
                        long promotionValue = resultSet.getLong("promotion_row_id");
                        Promotion promotion = resultSet.wasNull() ? null : new Promotion(promotionValue,
                                resultSet.getString("promotion_name"),
                                resultSet.getBigDecimal("promotion_discount_percent"),
                                localDateTime(resultSet.getTimestamp("promotion_starts_at")),
                                localDateTime(resultSet.getTimestamp("promotion_ends_at")),
                                resultSet.getBoolean("promotion_active"));
                        lines.add(new OrderPricingSnapshot.Line(detail, linkedPromotionId, promotion));
                    }
                } while (resultSet.next());
                return new OrderPricingSnapshot(order, lines, referenceTime);
            }
        }
    }

    @Override
    public OrderOpenResult openOrCreateForTable(long tableId, long createdBy) throws SQLException {
        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try {
                Boolean active = lockTable(connection, tableId);
                if (active == null) {
                    connection.commit();
                    return new OrderOpenResult(OrderOpenResult.Status.TABLE_NOT_FOUND, null);
                }

                List<FoodOrder> openOrders = findOpenForTable(connection, tableId);
                if (openOrders.size() > 1) {
                    connection.commit();
                    return new OrderOpenResult(OrderOpenResult.Status.MULTIPLE_OPEN_ORDERS, null);
                }
                if (!active) {
                    connection.commit();
                    return new OrderOpenResult(openOrders.isEmpty()
                            ? OrderOpenResult.Status.TABLE_INACTIVE
                            : OrderOpenResult.Status.INACTIVE_WITH_OPEN_ORDER, null);
                }
                if (!openOrders.isEmpty()) {
                    connection.commit();
                    return new OrderOpenResult(OrderOpenResult.Status.EXISTING, openOrders.getFirst());
                }

                long orderId;
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO orders(table_id, created_by, status, opened_at, closed_at) "
                                + "VALUES(?, ?, 'OPEN', CURRENT_TIMESTAMP, NULL)",
                        Statement.RETURN_GENERATED_KEYS)) {
                    statement.setLong(1, tableId);
                    statement.setLong(2, createdBy);
                    statement.executeUpdate();
                    try (ResultSet keys = statement.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("MySQL did not return the new order ID.");
                        orderId = keys.getLong(1);
                    }
                }

                FoodOrder created = findById(connection, orderId).orElseThrow(
                        () -> new SQLException("The newly created order could not be read back."));
                connection.commit();
                return new OrderOpenResult(OrderOpenResult.Status.CREATED, created);
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    @Override
    public OrderItemAddResult addFoodToOpenOrder(long orderId, long foodId, int quantity) throws SQLException {
        try (Connection connection = connections.open()) {
            connection.setAutoCommit(false);
            try {
                Long tableId = readOrderTableId(connection, orderId);
                if (tableId == null) return finish(connection, OrderItemAddResult.Status.ORDER_NOT_FOUND);

                Boolean tableActive = lockTable(connection, tableId);
                if (tableActive == null) return finish(connection, OrderItemAddResult.Status.TABLE_NOT_FOUND);
                if (!tableActive) return finish(connection, OrderItemAddResult.Status.TABLE_INACTIVE);

                LockedOrder order = lockOrder(connection, orderId);
                if (order == null) return finish(connection, OrderItemAddResult.Status.ORDER_NOT_FOUND);
                if (order.tableId() != tableId) {
                    return finish(connection, OrderItemAddResult.Status.ORDER_TABLE_CHANGED);
                }
                if (order.status() != OrderStatus.OPEN) {
                    return finish(connection, OrderItemAddResult.Status.ORDER_NOT_OPEN);
                }

                Long expectedCategoryId = readFoodCategoryId(connection, foodId);
                if (expectedCategoryId == null) {
                    return finish(connection, OrderItemAddResult.Status.FOOD_NOT_FOUND);
                }
                Boolean categoryActive = lockCategory(connection, expectedCategoryId);
                Food food = selectFood(connection, foodId, true).orElse(null);
                if (food == null) return finish(connection, OrderItemAddResult.Status.FOOD_NOT_FOUND);
                if (food.categoryId() != expectedCategoryId) {
                    return finish(connection, OrderItemAddResult.Status.FOOD_CATEGORY_CHANGED);
                }
                if (categoryActive == null) {
                    return finish(connection, OrderItemAddResult.Status.CATEGORY_NOT_FOUND);
                }
                if (!categoryActive) {
                    return finish(connection, OrderItemAddResult.Status.CATEGORY_INACTIVE);
                }
                if (!food.available()) {
                    return finish(connection, OrderItemAddResult.Status.FOOD_NOT_AVAILABLE);
                }

                ExistingLine line = findMergeableLine(connection, orderId, food);
                if (line != null && (long) line.quantity() + quantity > 1000) {
                    return finish(connection, OrderItemAddResult.Status.QUANTITY_LIMIT);
                }
                if (!subtotalFitsWithAdditional(connection, orderId, food.price(), quantity)) {
                    return finish(connection, OrderItemAddResult.Status.MONEY_LIMIT);
                }
                if (line != null) {
                    long updatedQuantity = (long) line.quantity() + quantity;
                    try (PreparedStatement statement = connection.prepareStatement(
                            "UPDATE order_details SET quantity = ? WHERE id = ? AND order_id = ? AND quantity = ?")) {
                        statement.setInt(1, (int) updatedQuantity);
                        statement.setLong(2, line.id());
                        statement.setLong(3, orderId);
                        statement.setInt(4, line.quantity());
                        if (statement.executeUpdate() != 1) {
                            throw new SQLException("Order detail changed while it was being updated.");
                        }
                    }
                    OrderDetail detail = findDetail(connection, line.id()).orElseThrow(
                            () -> new SQLException("The updated order detail could not be read back."));
                    connection.commit();
                    return new OrderItemAddResult(OrderItemAddResult.Status.MERGED, detail);
                }

                long detailId;
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO order_details(order_id, food_id, food_name_snapshot, quantity, unit_price, note) "
                                + "VALUES(?, ?, ?, ?, ?, NULL)", Statement.RETURN_GENERATED_KEYS)) {
                    statement.setLong(1, orderId);
                    statement.setLong(2, food.id());
                    statement.setString(3, food.name());
                    statement.setInt(4, quantity);
                    statement.setBigDecimal(5, food.price());
                    statement.executeUpdate();
                    try (ResultSet keys = statement.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("MySQL did not return the new order detail ID.");
                        detailId = keys.getLong(1);
                    }
                }
                OrderDetail detail = findDetail(connection, detailId).orElseThrow(
                        () -> new SQLException("The new order detail could not be read back."));
                connection.commit();
                return new OrderItemAddResult(OrderItemAddResult.Status.ADDED, detail);
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    @Override
    public RecommendationOrderAddResult addRecommendationToTable(long tableId, Long expectedOpenOrderId,
            long createdBy, RecommendationCommitGuard commitGuard,
            List<RecommendationLineRequest> requested) throws SQLException {
        List<RecommendationLineRequest> lines = requested.stream()
                .sorted(java.util.Comparator.comparingLong(RecommendationLineRequest::foodId)).toList();
        try (Connection connection = connections.open()) {
            connection.setAutoCommit(false);
            try {
                Boolean active = lockTable(connection, tableId);
                if (active == null) return finishRecommendation(connection,
                        RecommendationOrderAddResult.Status.TABLE_NOT_FOUND, null, List.of());
                List<FoodOrder> opens = findOpenForTable(connection, tableId);
                if (opens.size() > 1) return finishRecommendation(connection,
                        RecommendationOrderAddResult.Status.MULTIPLE_OPEN_ORDERS, null, List.of());
                if (expectedOpenOrderId == null ? !opens.isEmpty()
                        : opens.isEmpty() || opens.getFirst().id() != expectedOpenOrderId)
                    return finishRecommendation(connection, RecommendationOrderAddResult.Status.ORDER_CHANGED,
                            null, List.of());
                if (!active) return finishRecommendation(connection, opens.isEmpty()
                        ? RecommendationOrderAddResult.Status.TABLE_INACTIVE
                        : RecommendationOrderAddResult.Status.INACTIVE_WITH_OPEN_ORDER, null, List.of());
                long orderId;
                FoodOrder order;
                if (opens.isEmpty()) {
                    try (PreparedStatement statement = connection.prepareStatement(
                            "INSERT INTO orders(table_id, created_by, status, opened_at, closed_at) "
                                    + "VALUES(?, ?, 'OPEN', CURRENT_TIMESTAMP, NULL)", Statement.RETURN_GENERATED_KEYS)) {
                        statement.setLong(1, tableId); statement.setLong(2, createdBy); statement.executeUpdate();
                        try (ResultSet keys = statement.getGeneratedKeys()) {
                            if (!keys.next()) throw new SQLException("MySQL did not return the new order ID.");
                            orderId = keys.getLong(1);
                        }
                    }
                    order = findById(connection, orderId).orElseThrow();
                } else {
                    order = opens.getFirst(); orderId = order.id();
                    LockedOrder locked = lockOrder(connection, orderId);
                    if (locked == null || locked.status() != OrderStatus.OPEN || locked.tableId() != tableId)
                        return finishRecommendation(connection, RecommendationOrderAddResult.Status.ORDER_CHANGED,
                                null, List.of());
                }

                java.util.Map<Long, Long> categories = new java.util.TreeMap<>();
                for (RecommendationLineRequest line : lines) {
                    Long category = readFoodCategoryId(connection, line.foodId());
                    if (category == null) return finishRecommendation(connection,
                            RecommendationOrderAddResult.Status.FOOD_NOT_FOUND, null, List.of());
                    categories.put(line.foodId(), category);
                }
                for (Long categoryId : new java.util.TreeSet<>(categories.values())) {
                    Boolean categoryActive = lockCategory(connection, categoryId);
                    if (categoryActive == null) return finishRecommendation(connection,
                            RecommendationOrderAddResult.Status.CATEGORY_NOT_FOUND, null, List.of());
                    if (!categoryActive) return finishRecommendation(connection,
                            RecommendationOrderAddResult.Status.CATEGORY_INACTIVE, null, List.of());
                }
                // Promotion administration locks promotion rows before food rows; take supplemental
                // promotion locks here in ascending ID order so this transaction shares that order.
                java.util.Map<Long, LockedPromotion> promotions = new java.util.TreeMap<>();
                java.util.TreeSet<Long> linkedPromotions = new java.util.TreeSet<>();
                lines.stream().map(RecommendationLineRequest::expectedLinkedPromotionId)
                        .filter(java.util.Objects::nonNull).forEach(linkedPromotions::add);
                for (Long promotionId : linkedPromotions) {
                    LockedPromotion promotion = lockPromotionState(connection, promotionId);
                    if (promotion == null) return finishRecommendation(connection,
                            RecommendationOrderAddResult.Status.PRICE_CHANGED, null, List.of());
                    promotions.put(promotionId, promotion);
                }
                java.util.Map<Long, Food> foods = new java.util.TreeMap<>();
                for (RecommendationLineRequest line : lines) {
                    Food food = selectFood(connection, line.foodId(), true).orElse(null);
                    if (food == null) return finishRecommendation(connection,
                            RecommendationOrderAddResult.Status.FOOD_NOT_FOUND, null, List.of());
                    if (!java.util.Objects.equals(categories.get(food.id()), food.categoryId()))
                        return finishRecommendation(connection,
                                RecommendationOrderAddResult.Status.FOOD_CATEGORY_CHANGED, null, List.of());
                    if (!food.available()) return finishRecommendation(connection,
                            RecommendationOrderAddResult.Status.FOOD_NOT_AVAILABLE, null, List.of());
                    if (!java.util.Objects.equals(food.promotionId(), line.expectedLinkedPromotionId()))
                        return finishRecommendation(connection, RecommendationOrderAddResult.Status.PRICE_CHANGED,
                                null, List.of());
                    LockedPromotion linked = line.expectedLinkedPromotionId() == null ? null
                            : promotions.get(line.expectedLinkedPromotionId());
                    Promotion effective = linked != null && linked.promotion().isUsableAt(linked.referenceTime())
                            ? linked.promotion() : null;
                    if (effective == null ? line.expectedEffectivePromotionId() != null
                            : !java.util.Objects.equals(effective.id(), line.expectedEffectivePromotionId())
                            || !java.util.Objects.equals(effective.name(), line.expectedPromotionName())
                            || effective.discountPercent().compareTo(line.expectedPromotionPercent()) != 0)
                        return finishRecommendation(connection, RecommendationOrderAddResult.Status.PRICE_CHANGED,
                                null, List.of());
                    if (food.price().compareTo(line.expectedUnitPrice()) != 0)
                        return finishRecommendation(connection, RecommendationOrderAddResult.Status.PRICE_CHANGED,
                                null, List.of());
                    foods.put(food.id(), food);
                }
                lockOrderDetailsInIdOrder(connection, orderId);
                List<OrderDetail> added = new ArrayList<>();
                for (RecommendationLineRequest line : lines) {
                    Food food = foods.get(line.foodId());
                    ExistingLine existing = findMergeableLine(connection, orderId, food);
                    if (existing != null && (long) existing.quantity() + line.quantity() > 1000)
                        return finishRecommendation(connection,
                                RecommendationOrderAddResult.Status.QUANTITY_LIMIT, null, List.of());
                    if (!subtotalFitsWithAdditional(connection, orderId, food.price(), line.quantity()))
                        return finishRecommendation(connection,
                                RecommendationOrderAddResult.Status.MONEY_LIMIT, null, List.of());
                    long detailId;
                    if (existing != null) {
                        try (PreparedStatement statement = connection.prepareStatement(
                                "UPDATE order_details SET quantity = ? WHERE id = ? AND order_id = ? AND quantity = ?")) {
                            statement.setInt(1, existing.quantity() + line.quantity()); statement.setLong(2, existing.id());
                            statement.setLong(3, orderId); statement.setInt(4, existing.quantity());
                            if (statement.executeUpdate() != 1) throw new SQLException("Order detail changed concurrently.");
                        }
                        detailId = existing.id();
                    } else {
                        try (PreparedStatement statement = connection.prepareStatement(
                                "INSERT INTO order_details(order_id, food_id, food_name_snapshot, quantity, unit_price, note) "
                                        + "VALUES(?, ?, ?, ?, ?, NULL)", Statement.RETURN_GENERATED_KEYS)) {
                            statement.setLong(1, orderId); statement.setLong(2, food.id());
                            statement.setString(3, food.name()); statement.setInt(4, line.quantity());
                            statement.setBigDecimal(5, food.price()); statement.executeUpdate();
                            try (ResultSet keys = statement.getGeneratedKeys()) {
                                if (!keys.next()) throw new SQLException("MySQL did not return the order detail ID.");
                                detailId = keys.getLong(1);
                            }
                        }
                    }
                    added.add(findDetail(connection, detailId).orElseThrow());
                }
                if (commitGuard != null) commitGuard.verify();
                try { connection.commit(); }
                catch (SQLException uncertain) { throw new CommitOutcomeUnknownException(uncertain); }
                return new RecommendationOrderAddResult(RecommendationOrderAddResult.Status.ADDED,
                        order, added);
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception); throw exception;
            }
        }
    }

    private static RecommendationOrderAddResult finishRecommendation(Connection connection,
            RecommendationOrderAddResult.Status status, FoodOrder order, List<OrderDetail> details) throws SQLException {
        connection.rollback();
        return new RecommendationOrderAddResult(status, order, details);
    }

    @Override
    public OrderDetailMutationResult changeDetailQuantity(long orderId, long detailId, int delta)
            throws SQLException {
        if (delta != -1 && delta != 1) throw new IllegalArgumentException("Quantity delta must be -1 or 1.");
        try (Connection connection = connections.open()) {
            connection.setAutoCommit(false);
            try {
                Long tableId = readOrderTableId(connection, orderId);
                if (tableId == null) return finishMutation(connection, OrderDetailMutationResult.Status.ORDER_NOT_FOUND);
                Boolean active = lockTable(connection, tableId);
                if (active == null) return finishMutation(connection, OrderDetailMutationResult.Status.TABLE_NOT_FOUND);
                if (!active) return finishMutation(connection, OrderDetailMutationResult.Status.TABLE_INACTIVE);
                LockedOrder order = lockOrder(connection, orderId);
                if (order == null) return finishMutation(connection, OrderDetailMutationResult.Status.ORDER_NOT_FOUND);
                if (order.tableId() != tableId) {
                    return finishMutation(connection, OrderDetailMutationResult.Status.ORDER_TABLE_CHANGED);
                }
                if (order.status() != OrderStatus.OPEN) {
                    return finishMutation(connection, OrderDetailMutationResult.Status.ORDER_NOT_OPEN);
                }

                Long foodId = readDetailFoodId(connection, orderId, detailId);
                if (foodId == null) return finishMutation(connection, OrderDetailMutationResult.Status.DETAIL_NOT_FOUND);
                Food currentFood = null;
                if (delta > 0) {
                    Long categoryId = readFoodCategoryId(connection, foodId);
                    if (categoryId == null) {
                        return finishMutation(connection, OrderDetailMutationResult.Status.FOOD_NOT_FOUND);
                    }
                    Boolean categoryActive = lockCategory(connection, categoryId);
                    currentFood = selectFood(connection, foodId, true).orElse(null);
                    if (currentFood == null) {
                        return finishMutation(connection, OrderDetailMutationResult.Status.FOOD_NOT_FOUND);
                    }
                    if (currentFood.categoryId() != categoryId) {
                        return finishMutation(connection, OrderDetailMutationResult.Status.FOOD_CATEGORY_CHANGED);
                    }
                    if (categoryActive == null) {
                        return finishMutation(connection, OrderDetailMutationResult.Status.CATEGORY_NOT_FOUND);
                    }
                    if (!categoryActive) {
                        return finishMutation(connection, OrderDetailMutationResult.Status.CATEGORY_INACTIVE);
                    }
                    if (!currentFood.available()) {
                        return finishMutation(connection, OrderDetailMutationResult.Status.FOOD_NOT_AVAILABLE);
                    }
                }

                OrderDetail detail = findDetailForUpdate(connection, orderId, detailId).orElse(null);
                if (detail == null) return finishMutation(connection, OrderDetailMutationResult.Status.DETAIL_NOT_FOUND);
                if (detail.foodId() != foodId) {
                    return finishMutation(connection, OrderDetailMutationResult.Status.DETAIL_NOT_IN_ORDER);
                }
                if (delta > 0 && (!detail.foodNameSnapshot().equals(currentFood.name())
                        || detail.unitPrice().compareTo(currentFood.price()) != 0)) {
                    return finishMutation(connection, OrderDetailMutationResult.Status.FOOD_SNAPSHOT_CHANGED);
                }
                long updatedQuantity = (long) detail.quantity() + delta;
                if (updatedQuantity < 1) {
                    return finishMutation(connection, OrderDetailMutationResult.Status.MINIMUM_QUANTITY);
                }
                if (updatedQuantity > 1000) {
                    return finishMutation(connection, OrderDetailMutationResult.Status.QUANTITY_LIMIT);
                }
                if (delta > 0 && !subtotalFitsWithAdditional(connection, orderId, detail.unitPrice(), 1)) {
                    return finishMutation(connection, OrderDetailMutationResult.Status.MONEY_LIMIT);
                }
                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE order_details SET quantity = ? WHERE id = ? AND order_id = ? AND quantity = ?")) {
                    statement.setInt(1, (int) updatedQuantity);
                    statement.setLong(2, detailId);
                    statement.setLong(3, orderId);
                    statement.setInt(4, detail.quantity());
                    if (statement.executeUpdate() != 1) {
                        return finishMutation(connection, OrderDetailMutationResult.Status.DETAIL_NOT_FOUND);
                    }
                }
                OrderDetail updated = findDetail(connection, detailId).orElseThrow(
                        () -> new SQLException("The updated order detail could not be read back."));
                connection.commit();
                return new OrderDetailMutationResult(OrderDetailMutationResult.Status.UPDATED, updated);
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    @Override
    public OrderDetailMutationResult updateDetailNote(long orderId, long detailId, String note)
            throws SQLException {
        try (Connection connection = connections.open()) {
            connection.setAutoCommit(false);
            try {
                OrderDetailMutationResult.Status state = lockOpenOrderForMutation(connection, orderId);
                if (state != null) return finishMutation(connection, state);
                OrderDetail detail = findDetailForUpdate(connection, orderId, detailId).orElse(null);
                if (detail == null) return finishMutation(connection, OrderDetailMutationResult.Status.DETAIL_NOT_FOUND);
                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE order_details SET note = ? WHERE id = ? AND order_id = ?")) {
                    statement.setString(1, note);
                    statement.setLong(2, detailId);
                    statement.setLong(3, orderId);
                    if (statement.executeUpdate() != 1) {
                        return finishMutation(connection, OrderDetailMutationResult.Status.DETAIL_NOT_FOUND);
                    }
                }
                OrderDetail updated = findDetail(connection, detailId).orElseThrow(
                        () -> new SQLException("The updated order detail could not be read back."));
                connection.commit();
                return new OrderDetailMutationResult(OrderDetailMutationResult.Status.UPDATED, updated);
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    @Override
    public OrderDetailMutationResult deleteDetail(long orderId, long detailId) throws SQLException {
        try (Connection connection = connections.open()) {
            connection.setAutoCommit(false);
            try {
                OrderDetailMutationResult.Status state = lockOpenOrderForMutation(connection, orderId);
                if (state != null) return finishMutation(connection, state);
                if (findDetailForUpdate(connection, orderId, detailId).isEmpty()) {
                    return finishMutation(connection, OrderDetailMutationResult.Status.DETAIL_NOT_FOUND);
                }
                try (PreparedStatement statement = connection.prepareStatement(
                        "DELETE FROM order_details WHERE id = ? AND order_id = ?")) {
                    statement.setLong(1, detailId);
                    statement.setLong(2, orderId);
                    if (statement.executeUpdate() != 1) {
                        return finishMutation(connection, OrderDetailMutationResult.Status.DETAIL_NOT_FOUND);
                    }
                }
                connection.commit();
                return new OrderDetailMutationResult(OrderDetailMutationResult.Status.DELETED, null);
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    private static OrderDetailMutationResult.Status lockOpenOrderForMutation(Connection connection, long orderId)
            throws SQLException {
        Long tableId = readOrderTableId(connection, orderId);
        if (tableId == null) return OrderDetailMutationResult.Status.ORDER_NOT_FOUND;
        Boolean active = lockTable(connection, tableId);
        if (active == null) return OrderDetailMutationResult.Status.TABLE_NOT_FOUND;
        if (!active) return OrderDetailMutationResult.Status.TABLE_INACTIVE;
        LockedOrder order = lockOrder(connection, orderId);
        if (order == null) return OrderDetailMutationResult.Status.ORDER_NOT_FOUND;
        if (order.tableId() != tableId) return OrderDetailMutationResult.Status.ORDER_TABLE_CHANGED;
        if (order.status() != OrderStatus.OPEN) return OrderDetailMutationResult.Status.ORDER_NOT_OPEN;
        return null;
    }

    private static Long readDetailFoodId(Connection connection, long orderId, long detailId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT food_id FROM order_details WHERE id = ? AND order_id = ?")) {
            statement.setLong(1, detailId);
            statement.setLong(2, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getLong(1) : null;
            }
        }
    }

    private static Optional<OrderDetail> findDetailForUpdate(Connection connection, long orderId, long detailId)
            throws SQLException {
        String sql = "SELECT id, order_id, food_id, food_name_snapshot, quantity, unit_price, note "
                + "FROM order_details WHERE id = ? AND order_id = ? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, detailId);
            statement.setLong(2, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) return Optional.empty();
                return Optional.of(new OrderDetail(resultSet.getLong("id"), resultSet.getLong("order_id"),
                        resultSet.getLong("food_id"), resultSet.getString("food_name_snapshot"),
                        resultSet.getInt("quantity"), resultSet.getBigDecimal("unit_price"),
                        resultSet.getString("note")));
            }
        }
    }

    private static boolean subtotalFitsWithAdditional(Connection connection, long orderId,
                                                      java.math.BigDecimal additionalPrice, int additionalQuantity)
            throws SQLException {
        String sql = "SELECT unit_price, quantity FROM order_details WHERE order_id = ? ORDER BY id FOR UPDATE";
        java.math.BigDecimal total = java.math.BigDecimal.ZERO.setScale(2);
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    total = total.add(resultSet.getBigDecimal("unit_price")
                            .multiply(java.math.BigDecimal.valueOf(resultSet.getInt("quantity"))).setScale(2));
                    if (total.compareTo(OrderSummary.MAX_INVOICE_SUBTOTAL) > 0) return false;
                }
            }
        }
        total = total.add(additionalPrice.multiply(java.math.BigDecimal.valueOf(additionalQuantity)).setScale(2));
        return total.compareTo(OrderSummary.MAX_INVOICE_SUBTOTAL) <= 0;
    }

    private static OrderDetailMutationResult finishMutation(Connection connection,
                                                             OrderDetailMutationResult.Status status)
            throws SQLException {
        connection.commit();
        return new OrderDetailMutationResult(status, null);
    }

    private static java.time.LocalDateTime localDateTime(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }

    private static Boolean lockTable(Connection connection, long tableId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT is_active FROM restaurant_tables WHERE id = ? FOR UPDATE")) {
            statement.setLong(1, tableId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getBoolean(1) : null;
            }
        }
    }

    private static Long readOrderTableId(Connection connection, long orderId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT table_id FROM orders WHERE id = ?")) {
            statement.setLong(1, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getLong(1) : null;
            }
        }
    }

    private static LockedOrder lockOrder(Connection connection, long orderId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT table_id, status FROM orders WHERE id = ? FOR UPDATE")) {
            statement.setLong(1, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? new LockedOrder(resultSet.getLong("table_id"),
                        OrderStatus.valueOf(resultSet.getString("status"))) : null;
            }
        }
    }

    private static Long readFoodCategoryId(Connection connection, long foodId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT category_id FROM foods WHERE id = ?")) {
            statement.setLong(1, foodId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getLong(1) : null;
            }
        }
    }

    private static Boolean lockCategory(Connection connection, long categoryId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT is_active FROM categories WHERE id = ? FOR UPDATE")) {
            statement.setLong(1, categoryId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getBoolean(1) : null;
            }
        }
    }

    private static LockedPromotion lockPromotionState(Connection connection, long promotionId) throws SQLException {
        String sql = "SELECT id, name, discount_percent, starts_at, ends_at, is_active, "
                + "CURRENT_TIMESTAMP AS reference_time FROM promotions WHERE id = ? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, promotionId);
            try (ResultSet row = statement.executeQuery()) {
                if (!row.next()) return null;
                Promotion promotion = new Promotion(row.getLong("id"), row.getString("name"),
                        row.getBigDecimal("discount_percent"), row.getObject("starts_at", java.time.LocalDateTime.class),
                        row.getObject("ends_at", java.time.LocalDateTime.class), row.getBoolean("is_active"));
                return new LockedPromotion(promotion,
                        row.getObject("reference_time", java.time.LocalDateTime.class));
            }
        }
    }

    private static Optional<Food> selectFood(Connection connection, long foodId, boolean forUpdate)
            throws SQLException {
        String sql = "SELECT id, category_id, promotion_id, name, description, price, image_path, is_available, "
                + "created_at FROM foods WHERE id = ?" + (forUpdate ? " FOR UPDATE" : "");
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, foodId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) return Optional.empty();
                Timestamp createdAt = resultSet.getTimestamp("created_at");
                long promotionValue = resultSet.getLong("promotion_id");
                Long promotionId = resultSet.wasNull() ? null : promotionValue;
                return Optional.of(new Food(resultSet.getLong("id"), resultSet.getLong("category_id"),
                        promotionId, resultSet.getString("name"), resultSet.getString("description"),
                        resultSet.getBigDecimal("price"), resultSet.getString("image_path"),
                        resultSet.getBoolean("is_available"),
                        createdAt == null ? null : createdAt.toLocalDateTime()));
            }
        }
    }

    private static ExistingLine findMergeableLine(Connection connection, long orderId, Food food)
            throws SQLException {
        String sql = "SELECT id, quantity FROM order_details WHERE order_id = ? AND food_id = ? "
                + "AND BINARY food_name_snapshot = BINARY ? AND unit_price = ? AND note IS NULL "
                + "ORDER BY id LIMIT 1 FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            statement.setLong(2, food.id());
            statement.setString(3, food.name());
            statement.setBigDecimal(4, food.price());
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? new ExistingLine(resultSet.getLong("id"),
                        resultSet.getInt("quantity")) : null;
            }
        }
    }

    private static void lockOrderDetailsInIdOrder(Connection connection, long orderId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id FROM order_details WHERE order_id = ? ORDER BY id FOR UPDATE")) {
            statement.setLong(1, orderId);
            try (ResultSet rows = statement.executeQuery()) { while (rows.next()) rows.getLong(1); }
        }
    }

    private static Optional<OrderDetail> findDetail(Connection connection, long detailId) throws SQLException {
        String sql = "SELECT id, order_id, food_id, food_name_snapshot, quantity, unit_price, note "
                + "FROM order_details WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, detailId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) return Optional.empty();
                return Optional.of(new OrderDetail(resultSet.getLong("id"), resultSet.getLong("order_id"),
                        resultSet.getLong("food_id"), resultSet.getString("food_name_snapshot"),
                        resultSet.getInt("quantity"), resultSet.getBigDecimal("unit_price"),
                        resultSet.getString("note")));
            }
        }
    }

    private static OrderItemAddResult finish(Connection connection, OrderItemAddResult.Status status)
            throws SQLException {
        connection.commit();
        return new OrderItemAddResult(status, null);
    }

    private static List<FoodOrder> findOpenForTable(Connection connection, long tableId) throws SQLException {
        List<FoodOrder> orders = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(SELECT_ORDER
                + "WHERE table_id = ? AND status = 'OPEN' ORDER BY id FOR UPDATE")) {
            statement.setLong(1, tableId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) orders.add(mapOrder(resultSet));
            }
        }
        return orders;
    }

    private static Optional<FoodOrder> findById(Connection connection, long orderId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SELECT_ORDER + "WHERE id = ?")) {
            statement.setLong(1, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapOrder(resultSet)) : Optional.empty();
            }
        }
    }

    private static FoodOrder mapOrder(ResultSet resultSet) throws SQLException {
        Timestamp openedAt = resultSet.getTimestamp("opened_at");
        Timestamp closedAt = resultSet.getTimestamp("closed_at");
        return new FoodOrder(resultSet.getLong("id"), resultSet.getLong("table_id"),
                resultSet.getLong("created_by"), OrderStatus.valueOf(resultSet.getString("status")),
                openedAt == null ? null : openedAt.toLocalDateTime(),
                closedAt == null ? null : closedAt.toLocalDateTime());
    }

    private static OrderDataIntegrityException multipleOpenOrders() {
        return new OrderDataIntegrityException(
                "Dữ liệu bất nhất: bàn đang có nhiều đơn hàng OPEN. Hãy nhờ quản trị viên kiểm tra.");
    }

    private static void rollback(Connection connection, Exception failure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
        }
    }

    private record LockedOrder(long tableId, OrderStatus status) { }
    private record LockedPromotion(Promotion promotion, java.time.LocalDateTime referenceTime) { }

    private record ExistingLine(long id, int quantity) { }
}
