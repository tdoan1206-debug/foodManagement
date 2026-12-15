package com.foodmanagement.service;

import com.foodmanagement.dao.AccountRepository;
import com.foodmanagement.dao.CategoryRepository;
import com.foodmanagement.dao.FoodPersistenceException;
import com.foodmanagement.dao.FoodRepository;
import com.foodmanagement.dao.PromotionRepository;
import com.foodmanagement.model.Category;
import com.foodmanagement.model.Food;
import com.foodmanagement.model.Promotion;
import com.foodmanagement.model.SalesMenuItem;
import com.foodmanagement.model.SalesMenuSnapshot;
import com.foodmanagement.model.UserAccountDetails;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Food management business rules and authorization. */
public final class FoodService {
    private static final int NAME_MAX_LENGTH = 120;
    private static final int DESCRIPTION_MAX_LENGTH = 500;
    private static final int IMAGE_PATH_MAX_LENGTH = 500;

    private final FoodRepository foods;
    private final CategoryRepository categories;
    private final PromotionRepository promotions;
    private final AccountRepository accounts;
    private final SessionManager sessions;

    public FoodService(FoodRepository foods, CategoryRepository categories, PromotionRepository promotions,
                       AccountRepository accounts, SessionManager sessions) {
        this.foods = foods;
        this.categories = categories;
        this.promotions = promotions;
        this.accounts = accounts;
        this.sessions = sessions;
    }

    public List<Food> findAll() throws SQLException {
        requireActiveAdmin();
        return foods.findAll();
    }

    /** Foods available for selling in an active category. */
    public List<Food> findAvailable() throws SQLException {
        requireActiveSession();
        return foods.findAvailable();
    }

    /** Menu items and their currently usable offers, resolved from one database timestamp. */
    public List<SalesMenuItem> findAvailableForSales() throws SQLException {
        requireActiveSession();
        SalesMenuSnapshot snapshot = foods.findAvailableForSalesSnapshot();
        if (snapshot == null) {
            throw new BusinessException("Không đọc được thực đơn bán hàng. Vui lòng tải lại.");
        }
        if (!snapshot.entries().isEmpty() && snapshot.referenceTime() == null) {
            throw new BusinessException("Thiếu thời điểm tham chiếu của khuyến mại. Vui lòng nhờ quản trị viên kiểm tra.");
        }
        List<SalesMenuItem> result = new java.util.ArrayList<>();
        for (SalesMenuSnapshot.Entry entry : snapshot.entries()) {
            if (entry == null || entry.food() == null) {
                throw new BusinessException("Dữ liệu thực đơn không hợp lệ. Vui lòng nhờ quản trị viên kiểm tra.");
            }
            if (entry.linkedPromotionId() == null) {
                if (entry.promotion() != null) throw invalidPromotionLink();
                result.add(new SalesMenuItem(entry.food(), null));
                continue;
            }
            Promotion promotion = entry.promotion();
            if (promotion == null || promotion.id() != entry.linkedPromotionId()) throw invalidPromotionLink();
            PromotionRules.requireValidDiscount(promotion);
            result.add(new SalesMenuItem(entry.food(), promotion.isUsableAt(snapshot.referenceTime())
                    ? promotion : null));
        }
        return List.copyOf(result);
    }

    public Optional<Food> findById(long id) throws SQLException {
        requireActiveAdmin();
        validateId(id, "món ăn");
        return foods.findById(id);
    }

    public List<Food> search(String name, Long categoryId, Boolean available) throws SQLException {
        requireActiveAdmin();
        String query = name == null ? null : name.strip();
        if (categoryId != null) validateId(categoryId, "danh mục");
        return foods.search(query == null || query.isEmpty() ? null : query, categoryId, available);
    }

    public List<Category> findCategories() throws SQLException {
        requireActiveAdmin();
        return categories.findAll();
    }

    /** All promotions, including inactive or expired rows that may already be assigned to a food. */
    public List<Promotion> findPromotions() throws SQLException {
        requireActiveAdmin();
        return promotions.findAll();
    }

    /** Promotions that may be newly assigned at the current database time. */
    public List<Promotion> findUsablePromotions() throws SQLException {
        requireActiveAdmin();
        return promotions.findUsableNow();
    }

    public Food create(String name, long categoryId, BigDecimal price, String description, String imagePath,
                       Long promotionId, boolean available) throws SQLException {
        requireActiveAdmin();
        String validName = validateName(name);
        validateId(categoryId, "danh mục");
        BigDecimal validPrice = validatePrice(price);
        String validDescription = validateOptionalText(description, DESCRIPTION_MAX_LENGTH, "Mô tả");
        String validImagePath = validateOptionalText(imagePath, IMAGE_PATH_MAX_LENGTH, "Đường dẫn ảnh");
        validatePromotionForCreate(promotionId);
        if (foods.nameExists(validName, null)) throw duplicateName();
        try {
            return foods.create(validName, categoryId, promotionId, validPrice,
                    validDescription, validImagePath, available);
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    public Food update(long id, String name, long categoryId, BigDecimal price, String description, String imagePath,
                       Long promotionId, boolean available) throws SQLException {
        requireActiveAdmin();
        validateId(id, "món ăn");
        validateId(categoryId, "danh mục");
        String validName = validateName(name);
        BigDecimal validPrice = validatePrice(price);
        String validDescription = validateOptionalText(description, DESCRIPTION_MAX_LENGTH, "Mô tả");
        String validImagePath = validateOptionalText(imagePath, IMAGE_PATH_MAX_LENGTH, "Đường dẫn ảnh");
        Food existing = foods.findById(id).orElseThrow(() -> new BusinessException("Không tìm thấy món ăn cần cập nhật."));
        validatePromotionForUpdate(promotionId, existing.promotionId());
        if (foods.nameExists(validName, id)) throw duplicateName();
        try {
            return foods.update(id, validName, categoryId, promotionId, validPrice,
                    validDescription, validImagePath, available);
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    public Food stopSelling(long id) throws SQLException {
        return setAvailable(id, false);
    }

    public Food startSelling(long id) throws SQLException {
        return setAvailable(id, true);
    }

    public boolean hasOrderDetails(long id) throws SQLException {
        requireActiveAdmin();
        validateId(id, "món ăn");
        if (foods.findById(id).isEmpty()) throw new BusinessException("Không tìm thấy món ăn.");
        return foods.hasOrderDetails(id);
    }

    public void delete(long id) throws SQLException {
        requireActiveAdmin();
        validateId(id, "món ăn");
        try {
            foods.delete(id);
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    private Food setAvailable(long id, boolean available) throws SQLException {
        requireActiveAdmin();
        validateId(id, "món ăn");
        try {
            return foods.setAvailable(id, available);
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    private void validatePromotionForCreate(Long promotionId) throws SQLException {
        if (promotionId == null) return;
        validateId(promotionId, "khuyến mại");
        if (!promotions.isUsableNow(promotionId)) {
            throw new BusinessException("Khuyến mại không tồn tại hoặc hiện không áp dụng được.");
        }
    }

    private void validatePromotionForUpdate(Long promotionId, Long previousPromotionId) throws SQLException {
        if (promotionId == null) return;
        validateId(promotionId, "khuyến mại");
        if (promotionId.equals(previousPromotionId)) {
            if (promotions.findById(promotionId).isEmpty()) {
                throw new BusinessException("Khuyến mại đã chọn không còn tồn tại.");
            }
            return;
        }
        if (!promotions.isUsableNow(promotionId)) {
            throw new BusinessException("Khuyến mại không tồn tại hoặc hiện không áp dụng được.");
        }
    }

    private static BusinessException invalidPromotionLink() {
        return new BusinessException("Liên kết khuyến mại của món không hợp lệ. Vui lòng nhờ quản trị viên kiểm tra.");
    }

    private UserSession requireActiveAdmin() throws SQLException {
        UserSession session = requireActiveSession();
        if (session.role() != RoleCode.ADMIN) {
            throw new SecurityException("Bạn không có quyền quản lý món ăn.");
        }
        return session;
    }

    private UserSession requireActiveSession() throws SQLException {
        UserSession session = sessions.requireSession();
        UserAccountDetails current = accounts.findById(session.accountId()).orElse(null);
        if (current == null || !current.user().active() || !session.role().name().equals(current.role().code())) {
            sessions.endIfCurrent(session);
            throw new SecurityException("Tài khoản hoặc quyền truy cập đã thay đổi. Vui lòng đăng nhập lại.");
        }
        sessions.requireCurrent(session);
        return session;
    }

    private static String validateName(String name) {
        String value = name == null ? "" : name.strip();
        int length = value.codePointCount(0, value.length());
        if (length == 0) throw new BusinessException("Tên món ăn là bắt buộc.");
        if (length > NAME_MAX_LENGTH) throw new BusinessException("Tên món ăn không được vượt quá 120 ký tự.");
        return value;
    }

    private static BigDecimal validatePrice(BigDecimal price) {
        if (price == null) throw new BusinessException("Giá bán là bắt buộc.");
        if (price.signum() < 0) throw new BusinessException("Giá bán không được âm.");
        try {
            BigDecimal value = price.setScale(2, RoundingMode.UNNECESSARY);
            if (value.precision() > 12) throw new BusinessException("Giá bán vượt quá giới hạn DECIMAL(12,2).");
            return value;
        } catch (ArithmeticException exception) {
            throw new BusinessException("Giá bán chỉ được có tối đa 2 chữ số thập phân.");
        }
    }

    private static String validateOptionalText(String text, int maximum, String label) {
        if (text == null || text.isBlank()) return null;
        String value = text.strip();
        if (value.codePointCount(0, value.length()) > maximum) {
            throw new BusinessException(label + " không được vượt quá " + maximum + " ký tự.");
        }
        return value;
    }

    private static void validateId(long id, String field) {
        if (id <= 0) throw new BusinessException("Mã " + field + " không hợp lệ.");
    }

    private static BusinessException duplicateName() {
        return new BusinessException("Tên món ăn đã tồn tại.");
    }

    private static RuntimeException translate(SQLException exception) throws SQLException {
        if (exception instanceof FoodPersistenceException foodFailure) {
            return switch (foodFailure.reason()) {
                case FOOD_NOT_FOUND -> new BusinessException("Không tìm thấy món ăn.");
                case CATEGORY_NOT_FOUND -> new BusinessException("Danh mục đã chọn không còn tồn tại.");
                case CATEGORY_INACTIVE -> new BusinessException(
                        "Không thể tạo hoặc kích hoạt món trong danh mục đã ngừng sử dụng. "
                                + "Hãy ngừng bán món trước khi chuyển danh mục, hoặc chọn danh mục đang hoạt động.");
                case FOOD_CHANGED -> new BusinessException(
                        "Món ăn vừa được thay đổi đồng thời. Vui lòng tải lại món ăn rồi thử lại.");
                case ORDER_REFERENCED -> referencedFood();
            };
        }
        if (hasError(exception, 1062)) return duplicateName();
        if (hasError(exception, 1451)) return referencedFood();
        if (hasError(exception, 1452)) {
            return new BusinessException("Danh mục hoặc khuyến mại đã không còn tồn tại. Vui lòng tải lại dữ liệu.");
        }
        if (hasError(exception, 1205) || hasError(exception, 1213)) {
            return new BusinessException("Dữ liệu đang được cập nhật đồng thời. Vui lòng thử lại.");
        }
        throw exception;
    }

    private static BusinessException referencedFood() {
        return new BusinessException(
                "Không thể xóa món ăn vì món đã được sử dụng trong chi tiết đơn hàng. Hãy ngừng bán để bảo toàn lịch sử.");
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
}
