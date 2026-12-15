package com.foodmanagement.service;

import com.foodmanagement.dao.AccountRepository;
import com.foodmanagement.dao.PromotionDeleteResult;
import com.foodmanagement.dao.PromotionRepository;
import com.foodmanagement.model.Promotion;
import com.foodmanagement.model.PromotionCatalogSnapshot;
import com.foodmanagement.model.UserAccountDetails;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Promotion administration rules and authorization. */
public final class PromotionService {
    private static final int NAME_MAX_LENGTH = 100;

    private final PromotionRepository promotions;
    private final AccountRepository accounts;
    private final SessionManager sessions;

    public PromotionService(PromotionRepository promotions, AccountRepository accounts, SessionManager sessions) {
        this.promotions = promotions;
        this.accounts = accounts;
        this.sessions = sessions;
    }

    public List<Promotion> findAll() throws SQLException {
        requireActiveAdmin();
        return promotions.findAll();
    }

    public PromotionCatalogSnapshot findAllSnapshot() throws SQLException {
        requireActiveAdmin();
        return promotions.findAllSnapshot();
    }

    public Optional<Promotion> findById(long id) throws SQLException {
        requireActiveAdmin();
        validateId(id);
        return promotions.findById(id);
    }

    public Promotion create(String name, BigDecimal discountPercent, LocalDateTime startsAt,
                            LocalDateTime endsAt, boolean active) throws SQLException {
        requireActiveAdmin();
        String validName = validateName(name);
        BigDecimal validDiscount = validateDiscount(discountPercent);
        validateDates(startsAt, endsAt);
        if (promotions.nameExists(validName, null)) throw duplicateName();
        try {
            long id = promotions.create(validName, validDiscount, startsAt, endsAt, active);
            return new Promotion(id, validName, validDiscount, startsAt, endsAt, active);
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    public void update(long id, String name, BigDecimal discountPercent, LocalDateTime startsAt,
                       LocalDateTime endsAt, boolean active) throws SQLException {
        requireActiveAdmin();
        validateId(id);
        String validName = validateName(name);
        BigDecimal validDiscount = validateDiscount(discountPercent);
        validateDates(startsAt, endsAt);
        if (promotions.nameExists(validName, id)) throw duplicateName();
        try {
            if (!promotions.update(id, validName, validDiscount, startsAt, endsAt, active)) {
                throw new BusinessException("Không tìm thấy khuyến mại cần cập nhật.");
            }
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    public void setActive(long id, boolean active) throws SQLException {
        requireActiveAdmin();
        validateId(id);
        try {
            if (!promotions.setActive(id, active)) throw new BusinessException("Không tìm thấy khuyến mại.");
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    public void delete(long id) throws SQLException {
        requireActiveAdmin();
        validateId(id);
        if (promotions.findById(id).isEmpty()) throw new BusinessException("Không tìm thấy khuyến mại cần xóa.");
        if (promotions.hasFoods(id)) throw referencedPromotion();
        try {
            switch (promotions.deleteIfUnreferenced(id)) {
                case DELETED -> { }
                case NOT_FOUND -> throw new BusinessException("Không tìm thấy khuyến mại cần xóa.");
                case REFERENCED -> throw referencedPromotion();
            }
        } catch (SQLException exception) {
            if (hasError(exception, 1451)) throw referencedPromotion();
            throw translate(exception);
        }
    }

    private UserSession requireActiveAdmin() throws SQLException {
        UserSession session = sessions.requireSession();
        if (session.role() != RoleCode.ADMIN) {
            throw new SecurityException("Bạn không có quyền quản lý khuyến mại.");
        }
        UserAccountDetails current = accounts.findById(session.accountId()).orElse(null);
        if (current == null || !current.user().active() || !RoleCode.ADMIN.name().equals(current.role().code())) {
            sessions.endIfCurrent(session);
            throw new SecurityException("Quyền quản trị đã thay đổi. Vui lòng đăng nhập lại.");
        }
        sessions.requireCurrent(session);
        return session;
    }

    private static String validateName(String name) {
        String value = name == null ? "" : name.strip();
        int length = value.codePointCount(0, value.length());
        if (length == 0) throw new BusinessException("Tên khuyến mại là bắt buộc.");
        if (length > NAME_MAX_LENGTH) {
            throw new BusinessException("Tên khuyến mại không được vượt quá 100 ký tự.");
        }
        return value;
    }

    private static BigDecimal validateDiscount(BigDecimal discountPercent) {
        if (discountPercent == null) throw new BusinessException("Tỷ lệ giảm giá là bắt buộc.");
        BigDecimal value;
        try {
            value = discountPercent.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new BusinessException("Tỷ lệ giảm giá chỉ được có tối đa 2 chữ số thập phân.");
        }
        if (value.signum() <= 0 || value.compareTo(new BigDecimal("100.00")) > 0) {
            throw new BusinessException("Tỷ lệ giảm giá phải lớn hơn 0 và không vượt quá 100%.");
        }
        if (value.precision() > 5) {
            throw new BusinessException("Tỷ lệ giảm giá vượt quá giới hạn DECIMAL(5,2).");
        }
        return value;
    }

    private static void validateDates(LocalDateTime startsAt, LocalDateTime endsAt) {
        if (startsAt == null || endsAt == null) {
            throw new BusinessException("Thời gian bắt đầu và kết thúc là bắt buộc.");
        }
        if (!endsAt.isAfter(startsAt)) {
            throw new BusinessException("Thời gian kết thúc phải sau thời gian bắt đầu.");
        }
    }

    private static void validateId(long id) {
        if (id <= 0) throw new BusinessException("Mã khuyến mại không hợp lệ.");
    }

    private static BusinessException duplicateName() {
        return new BusinessException("Tên khuyến mại đã tồn tại.");
    }

    private static BusinessException referencedPromotion() {
        return new BusinessException(
                "Không thể xóa khuyến mại vì vẫn còn món ăn đang tham chiếu. Hãy ngừng áp dụng khuyến mại thay vì xóa.");
    }

    private static SQLException translate(SQLException exception) throws SQLException {
        if (hasError(exception, 1062)) throw duplicateName();
        if (hasError(exception, 1205) || hasError(exception, 1213)) {
            throw new BusinessException("Dữ liệu đang được cập nhật đồng thời. Vui lòng thử lại.");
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
}
