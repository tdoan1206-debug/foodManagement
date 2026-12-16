package com.foodmanagement.service;

import com.foodmanagement.ai.AIRecommendationOption;
import com.foodmanagement.ai.AIRecommendedItem;
import com.foodmanagement.dao.RecommendationLineRequest;
import com.foodmanagement.dao.RecommendationOrderAddResult;
import com.foodmanagement.dao.CommitOutcomeUnknownException;
import com.foodmanagement.model.RestaurantTable;
import com.foodmanagement.model.SalesMenuItem;
import com.foodmanagement.security.UserSession;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Authorization and current-menu validation for the atomic chatbot-to-POS operation. */
public final class RecommendationOrderService {
    private final OrderService ordersService;
    private final FoodService foods;
    private final RestaurantTableService tables;
    private final OrderPricingService pricing;
    private final Set<UUID> activeOperations = ConcurrentHashMap.newKeySet();
    private final Set<UUID> completedOperations = ConcurrentHashMap.newKeySet();

    public RecommendationOrderService(OrderService ordersService,
            FoodService foods, RestaurantTableService tables, OrderPricingService pricing) {
        this.ordersService = ordersService;
        this.foods = foods; this.tables = tables; this.pricing = pricing;
    }

    public List<RestaurantTable> availableTables() throws SQLException {
        requireAccess();
        Set<Long> inconsistent = new HashSet<>();
        for (RestaurantTable row : tables.findStatusInconsistencies()) inconsistent.add(row.id());
        return tables.findAll().stream().filter(RestaurantTable::active)
                .filter(row -> !inconsistent.contains(row.id())).toList();
    }

    public List<TableChoice> tableChoices() throws SQLException {
        List<RestaurantTable> rows = availableTables();
        List<TableChoice> choices = new ArrayList<>();
        for (RestaurantTable table : rows) {
            var open = ordersService.findOpenByTableId(table.id());
            choices.add(new TableChoice(table, open.map(com.foodmanagement.model.FoodOrder::id).orElse(null)));
        }
        return List.copyOf(choices);
    }

    public RecommendationOrderPreview preview(AIRecommendationOption option) throws SQLException {
        requireAccess();
        if (option == null || option.items().isEmpty()) throw new BusinessException("Phương án không có món hợp lệ.");
        Map<Long, SalesMenuItem> menu = new HashMap<>();
        for (SalesMenuItem item : foods.findAvailableForSales()) menu.put(item.food().id(), item);
        Map<Long,Integer> quantities = new TreeMap<>();
        for (AIRecommendedItem item : option.items()) {
            if (item.foodId() <= 0 || item.quantity() < 1 || item.quantity() > 1000)
                throw new BusinessException("Dữ liệu món trong phương án không hợp lệ.");
            quantities.merge(item.foodId(), item.quantity(), Math::addExact);
        }
        List<RecommendationOrderPreview.Line> lines = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        for (var entry : quantities.entrySet()) {
            if (entry.getValue() > 1000) throw new BusinessException("Số lượng món vượt giới hạn 1000.");
            SalesMenuItem item = menu.get(entry.getKey());
            if (item == null) throw new BusinessException("Một món hoặc danh mục đã ngừng bán. Hãy làm mới gợi ý.");
            Long effectivePromotionId = item.promotion() == null ? null : item.food().promotionId();
            var estimate = pricing.estimate(item.food().price(), entry.getValue(), effectivePromotionId,
                    item.promotion(), java.time.LocalDateTime.now());
            total = total.add(estimate.totalAmount()).setScale(2);
            BigDecimal suggestedTotal = option.items().stream().filter(candidate -> candidate.foodId() == item.food().id())
                    .map(AIRecommendedItem::estimatedTotal).filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2);
            boolean updated = option.items().stream().filter(candidate -> candidate.foodId() == item.food().id())
                    .anyMatch(candidate -> candidate.unitPrice() == null
                            || candidate.unitPrice().compareTo(item.food().price()) != 0)
                    || estimate.totalAmount().compareTo(suggestedTotal) != 0;
            lines.add(new RecommendationOrderPreview.Line(item.food().id(), item.food().name(), entry.getValue(),
                    item.food().price(), estimate.promotion() == null ? null : estimate.promotion().name(),
                    estimate.discountAmount(), estimate.totalAmount(), updated, item.food().promotionId(),
                    estimate.promotion() == null ? null : estimate.promotion().id(),
                    estimate.promotion() == null ? null : estimate.promotion().discountPercent()));
        }
        if (total.compareTo(com.foodmanagement.model.OrderSummary.MAX_INVOICE_SUBTOTAL) > 0)
            throw new BusinessException("Tổng tiền combo vượt giới hạn đơn hàng.");
        return new RecommendationOrderPreview(option.title(), lines, total);
    }

    public RecommendationOrderAddResult add(UUID operationId, UserSession expectedSession, long tableId,
            Long expectedOpenOrderId,
            RecommendationOrderPreview preview)
            throws SQLException {
        UserSession currentSession = ordersService.validateSalesSession();
        if (expectedSession == null || !expectedSession.equals(currentSession))
            throw new BusinessException("Phiên đăng nhập đã thay đổi. Hãy mở lại trợ lý AI.");
        if (operationId == null || preview == null || preview.lines().isEmpty())
            throw new BusinessException("Thông tin xác nhận không hợp lệ.");
        if (completedOperations.contains(operationId) || !activeOperations.add(operationId))
            throw new BusinessException("Thao tác này đã được xử lý. Hãy tải lại đơn trước khi tiếp tục.");
        try {
            List<RecommendationLineRequest> lines = preview.lines().stream()
                    .map(line -> new RecommendationLineRequest(line.foodId(), line.quantity(), line.unitPrice(),
                            line.linkedPromotionId(), line.effectivePromotionId(), line.promotionName(),
                            line.promotionPercent())).toList();
            RecommendationOrderAddResult result = ordersService.addRecommendationToTable(tableId,
                    expectedOpenOrderId, lines);
            if (result.status() == RecommendationOrderAddResult.Status.PRICE_CHANGED)
                throw new BusinessException("Giá hoặc khuyến mại đã thay đổi. Hãy cập nhật thông tin và xác nhận lại.");
            if (result.status() != RecommendationOrderAddResult.Status.ADDED)
                throw new BusinessException(message(result.status()));
            completedOperations.add(operationId);
            return result;
        } catch (CommitOutcomeUnknownException unknown) {
            completedOperations.add(operationId);
            throw new BusinessException("Không xác định được kết quả commit. Hãy tải lại đơn trước khi thử lại.");
        } finally { activeOperations.remove(operationId); }
    }

    public record TableChoice(RestaurantTable table, Long openOrderId) { }

    private void requireAccess() throws SQLException { ordersService.validateSalesSession(); }
    private static String message(RecommendationOrderAddResult.Status status) {
        return switch(status) {
            case TABLE_NOT_FOUND -> "Không tìm thấy bàn.";
            case TABLE_INACTIVE, INACTIVE_WITH_OPEN_ORDER -> "Bàn không còn khả dụng.";
            case MULTIPLE_OPEN_ORDERS, ORDER_CHANGED -> "Đơn hàng đã thay đổi. Hãy tải lại danh sách bàn.";
            case FOOD_NOT_FOUND, FOOD_NOT_AVAILABLE -> "Một món đã ngừng bán. Không có món nào được thêm.";
            case CATEGORY_NOT_FOUND, CATEGORY_INACTIVE -> "Danh mục món đã ngừng hoạt động.";
            case FOOD_CATEGORY_CHANGED -> "Danh mục món đã thay đổi. Hãy làm mới gợi ý.";
            case QUANTITY_LIMIT -> "Số lượng sau khi gộp vượt giới hạn.";
            case MONEY_LIMIT -> "Tổng tiền đơn hàng vượt giới hạn.";
            case PRICE_CHANGED -> "Giá hoặc khuyến mại đã thay đổi. Hãy xác nhận lại.";
            case ADDED -> "Đã thêm combo.";
        };
    }
}
