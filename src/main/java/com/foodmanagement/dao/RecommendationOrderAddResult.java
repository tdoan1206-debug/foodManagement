package com.foodmanagement.dao;

import com.foodmanagement.model.FoodOrder;
import com.foodmanagement.model.OrderDetail;
import java.util.List;

/** Atomic result of adding a recommendation to a table's current OPEN order. */
public record RecommendationOrderAddResult(Status status, FoodOrder order, List<OrderDetail> details) {
    public enum Status { ADDED, TABLE_NOT_FOUND, TABLE_INACTIVE, INACTIVE_WITH_OPEN_ORDER,
        MULTIPLE_OPEN_ORDERS, PRICE_CHANGED, FOOD_NOT_FOUND, FOOD_NOT_AVAILABLE,
        CATEGORY_NOT_FOUND, CATEGORY_INACTIVE, FOOD_CATEGORY_CHANGED, QUANTITY_LIMIT, MONEY_LIMIT,
        ORDER_CHANGED }
    public RecommendationOrderAddResult { details = details == null ? List.of() : List.copyOf(details); }
}
