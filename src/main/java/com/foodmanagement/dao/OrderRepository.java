package com.foodmanagement.dao;

import com.foodmanagement.model.FoodOrder;
import com.foodmanagement.model.OrderDetail;
import com.foodmanagement.model.OrderPricingSnapshot;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Persistence operations for order opening, snapshot reads, and OPEN order detail mutations. */
public interface OrderRepository {
    Optional<FoodOrder> findById(long orderId) throws SQLException;

    Optional<FoodOrder> findOpenByTableId(long tableId) throws SQLException;

    boolean hasOpenOrder(long tableId) throws SQLException;

    List<OrderDetail> findDetailsByOrderId(long orderId) throws SQLException;

    OrderPricingSnapshot findPricingSnapshotByOrderId(long orderId) throws SQLException;

    /** Locks the table and opens/reuses its order in one transaction. */
    OrderOpenResult openOrCreateForTable(long tableId, long createdBy) throws SQLException;

    /** Locks the table, OPEN order, category and food before adding a price snapshot. */
    OrderItemAddResult addFoodToOpenOrder(long orderId, long foodId, int quantity) throws SQLException;

    /** Adds all lines to an AVAILABLE table or its current OPEN order in one transaction. */
    default RecommendationOrderAddResult addRecommendationToTable(long tableId, Long expectedOpenOrderId,
            long createdBy, RecommendationCommitGuard commitGuard,
            List<RecommendationLineRequest> lines) throws SQLException {
        throw new UnsupportedOperationException("Atomic recommendation add is not supported.");
    }

    OrderDetailMutationResult changeDetailQuantity(long orderId, long detailId, int delta) throws SQLException;

    OrderDetailMutationResult updateDetailNote(long orderId, long detailId, String note) throws SQLException;

    OrderDetailMutationResult deleteDetail(long orderId, long detailId) throws SQLException;
}
