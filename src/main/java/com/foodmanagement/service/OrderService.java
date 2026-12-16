package com.foodmanagement.service;

import com.foodmanagement.dao.AccountRepository;
import com.foodmanagement.dao.OrderDataIntegrityException;
import com.foodmanagement.dao.OrderItemAddResult;
import com.foodmanagement.dao.OrderDetailMutationResult;
import com.foodmanagement.dao.OrderOpenResult;
import com.foodmanagement.dao.OrderRepository;
import com.foodmanagement.model.FoodOrder;
import com.foodmanagement.model.OrderDetail;
import com.foodmanagement.model.OrderPricingSnapshot;
import com.foodmanagement.model.OrderStatus;
import com.foodmanagement.model.OrderSummary;
import com.foodmanagement.model.UserAccountDetails;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Order access, sales authorization, and opening rules. */
public final class OrderService {
    private final OrderRepository orders;
    private final AccountRepository accounts;
    private final SessionManager sessions;
    private final OrderPricingService pricing;

    public OrderService(OrderRepository orders, AccountRepository accounts, SessionManager sessions) {
        this(orders, accounts, sessions, new OrderPricingService());
    }

    public OrderService(OrderRepository orders, AccountRepository accounts, SessionManager sessions,
                        OrderPricingService pricing) {
        this.orders = orders;
        this.accounts = accounts;
        this.sessions = sessions;
        this.pricing = pricing;
    }

    public Optional<FoodOrder> findById(long orderId) throws SQLException {
        requireSalesAccess();
        validateId(orderId, "Mã đơn hàng");
        return read(() -> orders.findById(orderId));
    }

    public Optional<FoodOrder> findOpenByTableId(long tableId) throws SQLException {
        requireSalesAccess();
        validateId(tableId, "Mã bàn");
        Optional<FoodOrder> found = read(() -> orders.findOpenByTableId(tableId));
        found.ifPresent(order -> requireMatchingOpenOrder(order, tableId));
        return found;
    }

    public boolean hasOpenOrder(long tableId) throws SQLException {
        requireSalesAccess();
        validateId(tableId, "Mã bàn");
        return read(() -> orders.hasOpenOrder(tableId));
    }

    public UserSession validateSalesSession() throws SQLException { return requireSalesAccess(); }

    public com.foodmanagement.dao.RecommendationOrderAddResult addRecommendationToTable(long tableId,
            Long expectedOpenOrderId,
            List<com.foodmanagement.dao.RecommendationLineRequest> lines) throws SQLException {
        UserSession session = requireSalesAccess();
        validateId(tableId, "Mã bàn");
        if (lines == null || lines.isEmpty()) throw new BusinessException("Phương án không có món hợp lệ.");
        java.util.Map<Long, Integer> merged = new java.util.TreeMap<>();
        java.util.Map<Long, com.foodmanagement.dao.RecommendationLineRequest> firstLines = new java.util.HashMap<>();
        for (var line : lines) {
            if (line == null || line.foodId() <= 0 || line.quantity() < 1 || line.quantity() > 1000
                    || line.expectedUnitPrice() == null || line.expectedUnitPrice().signum() < 0)
                throw new BusinessException("Dữ liệu món trong phương án không hợp lệ.");
            try { merged.merge(line.foodId(), line.quantity(), Math::addExact); }
            catch (ArithmeticException overflow) {
                throw new BusinessException("Tổng số lượng sau khi gộp vượt giới hạn cho phép.");
            }
            var previous = firstLines.putIfAbsent(line.foodId(), line);
            if (previous != null && (!previous.expectedUnitPrice().equals(line.expectedUnitPrice())
                    || !java.util.Objects.equals(previous.expectedLinkedPromotionId(), line.expectedLinkedPromotionId())
                    || !java.util.Objects.equals(previous.expectedEffectivePromotionId(), line.expectedEffectivePromotionId())
                    || !java.util.Objects.equals(previous.expectedPromotionName(), line.expectedPromotionName())
                    || !java.util.Objects.equals(previous.expectedPromotionPercent(), line.expectedPromotionPercent())))
                throw new BusinessException("Dữ liệu giá hoặc khuyến mại của món trùng lặp không nhất quán.");
        }
        if (merged.values().stream().anyMatch(quantity -> quantity > 1000))
            throw new BusinessException("Số lượng món vượt giới hạn 1000.");
        List<com.foodmanagement.dao.RecommendationLineRequest> normalized = merged.entrySet().stream()
                .map(entry -> firstLines.get(entry.getKey()))
                .map(line -> new com.foodmanagement.dao.RecommendationLineRequest(line.foodId(),
                        merged.get(line.foodId()), line.expectedUnitPrice(), line.expectedLinkedPromotionId(),
                        line.expectedEffectivePromotionId(), line.expectedPromotionName(),
                        line.expectedPromotionPercent())).toList();
        try {
            return orders.addRecommendationToTable(tableId, expectedOpenOrderId, session.accountId(), () -> {
                UserSession current = requireSalesAccess();
                if (!session.equals(current)) throw new SecurityException("Phiên bán hàng đã thay đổi.");
            }, normalized);
        } catch (OrderDataIntegrityException exception) {
            throw new BusinessException(exception.getMessage());
        } catch (SQLException exception) { throw translate(exception); }
    }

    public List<OrderDetail> findDetailsByOrderId(long orderId) throws SQLException {
        requireSalesAccess();
        validateId(orderId, "Mã đơn hàng");
        try {
            if (orders.findById(orderId).isEmpty()) throw new BusinessException("Không tìm thấy đơn hàng.");
            return orders.findDetailsByOrderId(orderId);
        } catch (OrderDataIntegrityException exception) {
            throw new BusinessException(exception.getMessage());
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    /** Reads order, current food-promotion links, and one reference time, then calculates all amounts. */
    public OrderSummary findSummaryByOrderId(long orderId) throws SQLException {
        requireSalesAccess();
        validateId(orderId, "Mã đơn hàng");
        try {
            OrderPricingSnapshot snapshot = orders.findPricingSnapshotByOrderId(orderId);
            if (snapshot == null) throw new BusinessException("Không tìm thấy đơn hàng.");
            return pricing.calculate(snapshot);
        } catch (OrderDataIntegrityException exception) {
            throw new BusinessException(exception.getMessage());
        } catch (ArithmeticException exception) {
            throw new BusinessException("Tổng tiền đơn hàng vượt giới hạn lưu trữ. Vui lòng nhờ quản trị viên kiểm tra.");
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    /** Returns the existing OPEN order or creates one for an active table. */
    public FoodOrder openOrCreateForTable(long tableId) throws SQLException {
        UserSession session = requireSalesAccess();
        validateId(tableId, "Mã bàn");
        try {
            OrderOpenResult result = orders.openOrCreateForTable(tableId, session.accountId());
            return switch (result.status()) {
                case CREATED, EXISTING -> requireMatchingOpenOrder(result.order(), tableId);
                case TABLE_NOT_FOUND -> throw new BusinessException("Không tìm thấy bàn.");
                case TABLE_INACTIVE -> throw new BusinessException("Bàn đã ngừng hoạt động, không thể mở đơn hàng.");
                case INACTIVE_WITH_OPEN_ORDER -> throw new BusinessException(
                        "Dữ liệu bất nhất: bàn đã ngừng hoạt động nhưng vẫn có đơn OPEN. Hãy nhờ quản trị viên kiểm tra.");
                case MULTIPLE_OPEN_ORDERS -> throw new BusinessException(
                        "Dữ liệu bất nhất: bàn đang có nhiều đơn hàng OPEN. Hãy nhờ quản trị viên kiểm tra.");
            };
        } catch (OrderDataIntegrityException exception) {
            throw new BusinessException(exception.getMessage());
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    /** Adds a current menu item; the unit price is always read and snapshotted in the DAO transaction. */
    public OrderDetail addFoodToOpenOrder(long orderId, long foodId, int quantity) throws SQLException {
        requireSalesAccess();
        validateId(orderId, "Mã đơn hàng");
        validateId(foodId, "Mã món ăn");
        if (quantity < 1 || quantity > 1000) {
            throw new BusinessException("Số lượng món phải từ 1 đến 1000.");
        }
        try {
            OrderItemAddResult result = orders.addFoodToOpenOrder(orderId, foodId, quantity);
            OrderDetail detail = switch (result.status()) {
                case ADDED, MERGED -> result.detail();
                case ORDER_NOT_FOUND -> throw new BusinessException("Không tìm thấy đơn hàng.");
                case TABLE_NOT_FOUND -> throw new BusinessException("Không tìm thấy bàn của đơn hàng.");
                case TABLE_INACTIVE -> throw new BusinessException(
                        "Bàn đã ngừng hoạt động. Không thể gọi thêm món vào đơn.");
                case ORDER_NOT_OPEN -> throw new BusinessException("Đơn hàng đã đóng. Không thể gọi thêm món.");
                case ORDER_TABLE_CHANGED -> throw new BusinessException(
                        "Dữ liệu bàn và đơn hàng vừa thay đổi. Vui lòng tải lại đơn.");
                case FOOD_NOT_FOUND -> throw new BusinessException("Không tìm thấy món ăn.");
                case FOOD_NOT_AVAILABLE -> throw new BusinessException(
                        "Món ăn đã ngừng kinh doanh. Vui lòng làm mới thực đơn.");
                case CATEGORY_NOT_FOUND -> throw new BusinessException(
                        "Danh mục món ăn không còn tồn tại. Vui lòng làm mới thực đơn.");
                case CATEGORY_INACTIVE -> throw new BusinessException(
                        "Danh mục món ăn đã ngừng hoạt động. Vui lòng làm mới thực đơn.");
                case FOOD_CATEGORY_CHANGED -> throw new BusinessException(
                        "Món ăn vừa được chuyển danh mục. Vui lòng làm mới thực đơn.");
                case QUANTITY_LIMIT -> throw new BusinessException(
                        "Tổng số lượng của dòng món này không thể vượt quá 1000.");
                case MONEY_LIMIT -> throw new BusinessException(
                        "Tổng tiền đơn hàng vượt giới hạn DECIMAL(14,2). Không thể thêm món.");
            };
            if (detail.orderId() != orderId || detail.foodId() != foodId) {
                throw new BusinessException(
                        "Dữ liệu bất nhất: món vừa lưu không khớp với đơn hàng hiện tại. Hãy tải lại đơn.");
            }
            return detail;
        } catch (OrderDataIntegrityException exception) {
            throw new BusinessException(exception.getMessage());
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    /** Applies a relative quantity change so stale UI values cannot overwrite another staff member's update. */
    public OrderDetail changeDetailQuantity(long orderId, long detailId, int delta) throws SQLException {
        requireSalesAccess();
        validateId(orderId, "Mã đơn hàng");
        validateId(detailId, "Mã chi tiết món");
        if (delta != -1 && delta != 1) throw new BusinessException("Thao tác số lượng không hợp lệ.");
        OrderDetailMutationResult result = mutate(() -> orders.changeDetailQuantity(orderId, detailId, delta));
        return mutationDetail(result);
    }

    public OrderDetail updateDetailNote(long orderId, long detailId, String rawNote) throws SQLException {
        requireSalesAccess();
        validateId(orderId, "Mã đơn hàng");
        validateId(detailId, "Mã chi tiết món");
        String normalizedNote = rawNote == null ? null : rawNote.strip();
        if (normalizedNote != null && normalizedNote.codePointCount(0, normalizedNote.length()) > 255) {
            throw new BusinessException("Ghi chú không được vượt quá 255 ký tự.");
        }
        if (normalizedNote != null && normalizedNote.isEmpty()) normalizedNote = null;
        final String note = normalizedNote;
        OrderDetailMutationResult result = mutate(() -> orders.updateDetailNote(orderId, detailId, note));
        return mutationDetail(result);
    }

    public void deleteDetail(long orderId, long detailId) throws SQLException {
        requireSalesAccess();
        validateId(orderId, "Mã đơn hàng");
        validateId(detailId, "Mã chi tiết món");
        OrderDetailMutationResult result = mutate(() -> orders.deleteDetail(orderId, detailId));
        if (result.status() != OrderDetailMutationResult.Status.DELETED) {
            mutationDetail(result);
        }
    }

    private OrderDetailMutationResult mutate(SqlMutation mutation) throws SQLException {
        try {
            return mutation.run();
        } catch (OrderDataIntegrityException exception) {
            throw new BusinessException(exception.getMessage());
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    private static OrderDetail mutationDetail(OrderDetailMutationResult result) {
        if (result.status() == OrderDetailMutationResult.Status.UPDATED && result.detail() != null) {
            return result.detail();
        }
        throw new BusinessException(switch (result.status()) {
            case ORDER_NOT_FOUND -> "Không tìm thấy đơn hàng.";
            case TABLE_NOT_FOUND -> "Không tìm thấy bàn của đơn hàng.";
            case TABLE_INACTIVE -> "Bàn đã ngừng hoạt động. Không thể cập nhật đơn.";
            case ORDER_NOT_OPEN -> "Đơn hàng đã đóng. Không thể cập nhật món.";
            case ORDER_TABLE_CHANGED -> "Dữ liệu bàn và đơn hàng vừa thay đổi. Vui lòng tải lại đơn.";
            case DETAIL_NOT_FOUND -> "Chi tiết món không còn trong đơn. Dữ liệu đã được làm mới.";
            case DETAIL_NOT_IN_ORDER -> "Chi tiết món không thuộc đơn hàng hiện tại.";
            case MINIMUM_QUANTITY -> "Số lượng tối thiểu của món là 1. Hãy xóa món nếu không cần nữa.";
            case QUANTITY_LIMIT -> "Số lượng của dòng món không thể vượt quá 1000.";
            case FOOD_NOT_FOUND -> "Món ăn không còn tồn tại. Không thể tăng số lượng.";
            case CATEGORY_NOT_FOUND -> "Danh mục món ăn không còn tồn tại. Không thể tăng số lượng.";
            case CATEGORY_INACTIVE -> "Danh mục món đã ngừng hoạt động. Không thể tăng dòng món cũ.";
            case FOOD_NOT_AVAILABLE -> "Món đã ngừng kinh doanh. Không thể tăng dòng món cũ.";
            case FOOD_CATEGORY_CHANGED -> "Món vừa được chuyển danh mục. Vui lòng làm mới thực đơn.";
            case FOOD_SNAPSHOT_CHANGED -> "Tên hoặc giá món đã thay đổi. Hãy gọi thêm món từ thực đơn hiện tại.";
            case MONEY_LIMIT -> "Tổng tiền đơn hàng vượt giới hạn DECIMAL(14,2).";
            case DELETED -> "Chi tiết món đã bị xóa.";
            case UPDATED -> "Không thể cập nhật chi tiết món. Vui lòng tải lại đơn.";
        });
    }

    private UserSession requireSalesAccess() throws SQLException {
        return SalesAccess.require(accounts, sessions);
    }

    private static void validateId(long id, String label) {
        if (id <= 0) throw new BusinessException(label + " không hợp lệ.");
    }

    private static FoodOrder requireMatchingOpenOrder(FoodOrder order, long tableId) {
        if (order.status() != OrderStatus.OPEN || order.tableId() != tableId) {
            throw new BusinessException(
                    "Dữ liệu bất nhất: thao tác mở bàn không trả về đúng đơn OPEN. Hãy nhờ quản trị viên kiểm tra.");
        }
        return order;
    }

    private static <T> T read(SqlRead<T> read) throws SQLException {
        try {
            return read.run();
        } catch (OrderDataIntegrityException exception) {
            throw new BusinessException(exception.getMessage());
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    private static SQLException translate(SQLException exception) {
        if (hasError(exception, 1062)) {
            throw new BusinessException("Đơn hàng OPEN vừa được mở cho bàn này. Vui lòng tải lại bàn rồi thử lại.");
        }
        if (hasError(exception, 1205) || hasError(exception, 1213)
                || "40001".equals(exception.getSQLState())) {
            throw new BusinessException("Bàn đang được cập nhật đồng thời. Vui lòng tải lại rồi thử lại.");
        }
        if (hasError(exception, 1452)) {
            throw new BusinessException("Đơn hàng, bàn hoặc món ăn vừa thay đổi. Vui lòng tải lại dữ liệu.");
        }
        return exception;
    }

    private static boolean hasError(SQLException exception, int errorCode) {
        for (SQLException current = exception; current != null; current = current.getNextException()) {
            if (current.getErrorCode() == errorCode) return true;
            for (Throwable cause = current.getCause(); cause != null; cause = cause.getCause()) {
                if (cause instanceof SQLException nested && nested.getErrorCode() == errorCode) return true;
            }
        }
        return false;
    }

    @FunctionalInterface
    private interface SqlRead<T> {
        T run() throws SQLException;
    }

    @FunctionalInterface
    private interface SqlMutation {
        OrderDetailMutationResult run() throws SQLException;
    }
}
