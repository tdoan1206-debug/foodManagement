package com.foodmanagement.service;

import com.foodmanagement.dao.AccountRepository;
import com.foodmanagement.dao.CategoryDeactivationResult;
import com.foodmanagement.dao.CategoryRepository;
import com.foodmanagement.model.Category;
import com.foodmanagement.model.UserAccountDetails;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Category business rules and authorization. */
public final class CategoryService {
    private static final int NAME_MAX_LENGTH = 80;
    private static final int DESCRIPTION_MAX_LENGTH = 255;

    private final CategoryRepository categories;
    private final AccountRepository accounts;
    private final SessionManager sessions;

    public CategoryService(CategoryRepository categories, AccountRepository accounts, SessionManager sessions) {
        this.categories = categories;
        this.accounts = accounts;
        this.sessions = sessions;
    }

    public List<Category> findAll() throws SQLException {
        requireActiveAdmin();
        return categories.findAll();
    }

    public List<Category> findActive() throws SQLException {
        requireActiveAdmin();
        return categories.findActive();
    }

    /** Read-only category list for ADMIN/STAFF sales screens; management APIs remain ADMIN-only. */
    public List<Category> findActiveForSales() throws SQLException {
        UserSession session = sessions.requireSession();
        if (session.role() != RoleCode.ADMIN && session.role() != RoleCode.STAFF) {
            throw new SecurityException("Bạn không có quyền xem danh mục thực đơn.");
        }
        UserAccountDetails current = accounts.findById(session.accountId()).orElse(null);
        if (current == null || !current.user().active()
                || !session.role().name().equals(current.role().code())) {
            sessions.endIfCurrent(session);
            throw new SecurityException("Tài khoản hoặc quyền truy cập đã thay đổi. Vui lòng đăng nhập lại.");
        }
        sessions.requireCurrent(session);
        return categories.findActive();
    }

    public Optional<Category> findById(long id) throws SQLException {
        requireActiveAdmin();
        validateId(id);
        return categories.findById(id);
    }

    public List<Category> search(String name, Boolean active) throws SQLException {
        requireActiveAdmin();
        String query = name == null ? null : name.strip();
        return categories.search(query == null || query.isEmpty() ? null : query, active);
    }

    public Category create(String name, String description) throws SQLException {
        return create(name, description, null);
    }

    public Category create(String name, String description, String imagePath) throws SQLException {
        requireActiveAdmin();
        String validName = validateName(name);
        String validDescription = validateDescription(description);
        if (categories.nameExists(validName, null)) throw duplicateName();
        try {
            long id = categories.create(validName, validDescription, imagePath);
            return categories.findById(id).orElseThrow(() -> new SQLException("Không tìm thấy danh mục vừa tạo."));
        } catch (SQLException exception) {
            if (isDuplicateKey(exception)) throw duplicateName();
            throw exception;
        }
    }

    public void update(long id, String name, String description) throws SQLException {
        update(id, name, description, null);
    }

    public void update(long id, String name, String description, String imagePath) throws SQLException {
        requireActiveAdmin();
        validateId(id);
        String validName = validateName(name);
        String validDescription = validateDescription(description);
        if (categories.nameExists(validName, id)) throw duplicateName();
        try {
            if (!categories.update(id, validName, validDescription, imagePath)) {
                throw new BusinessException("Không tìm thấy danh mục cần cập nhật.");
            }
        } catch (SQLException exception) {
            if (isDuplicateKey(exception)) throw duplicateName();
            throw exception;
        }
    }

    public void deactivate(long id) throws SQLException {
        requireActiveAdmin();
        validateId(id);
        switch (categories.deactivateIfNoAvailableFoods(id)) {
            case DEACTIVATED -> { }
            case NOT_FOUND -> throw new BusinessException("Không tìm thấy danh mục.");
            case HAS_AVAILABLE_FOODS -> throw new BusinessException(
                    "Không thể ngừng sử dụng danh mục vì vẫn còn món ăn đang bán. "
                            + "Vui lòng ngừng bán hoặc chuyển danh mục của các món ăn trước.");
        }
    }

    public void activate(long id) throws SQLException {
        setActive(id, true);
    }

    public boolean hasFoods(long id) throws SQLException {
        requireActiveAdmin();
        validateId(id);
        if (categories.findById(id).isEmpty()) throw new BusinessException("Không tìm thấy danh mục.");
        return categories.hasFoods(id);
    }

    public boolean hasAvailableFoods(long id) throws SQLException {
        requireActiveAdmin();
        validateId(id);
        if (categories.findById(id).isEmpty()) throw new BusinessException("Không tìm thấy danh mục.");
        return categories.hasAvailableFoods(id);
    }

    public void delete(long id) throws SQLException {
        requireActiveAdmin();
        validateId(id);
        if (categories.findById(id).isEmpty()) throw new BusinessException("Không tìm thấy danh mục cần xóa.");
        if (categories.hasFoods(id)) {
            throw new BusinessException("Danh mục đang được món ăn sử dụng. Hãy ngừng sử dụng danh mục để bảo toàn dữ liệu.");
        }
        try {
            if (!categories.delete(id)) throw new BusinessException("Không tìm thấy danh mục cần xóa.");
        } catch (SQLException exception) {
            if (isForeignKeyReference(exception)) {
                throw new BusinessException("Danh mục đang được món ăn sử dụng. Hãy ngừng sử dụng danh mục để bảo toàn dữ liệu.");
            }
            throw exception;
        }
    }

    private void setActive(long id, boolean active) throws SQLException {
        requireActiveAdmin();
        validateId(id);
        if (!categories.setActive(id, active)) throw new BusinessException("Không tìm thấy danh mục.");
    }

    private UserSession requireActiveAdmin() throws SQLException {
        UserSession session = sessions.requireSession();
        if (session.role() != RoleCode.ADMIN) {
            throw new SecurityException("Bạn không có quyền quản lý danh mục.");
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
        if (length == 0) throw new BusinessException("Tên danh mục là bắt buộc.");
        if (length > NAME_MAX_LENGTH) throw new BusinessException("Tên danh mục không được vượt quá 80 ký tự.");
        return value;
    }

    private static String validateDescription(String description) {
        if (description == null || description.isBlank()) return null;
        String value = description.strip();
        if (value.codePointCount(0, value.length()) > DESCRIPTION_MAX_LENGTH) {
            throw new BusinessException("Mô tả danh mục không được vượt quá 255 ký tự.");
        }
        return value;
    }

    private static void validateId(long id) {
        if (id <= 0) throw new BusinessException("Mã danh mục không hợp lệ.");
    }

    private static BusinessException duplicateName() {
        return new BusinessException("Tên danh mục đã tồn tại.");
    }

    private static boolean isDuplicateKey(SQLException exception) {
        for (SQLException current = exception; current != null; current = current.getNextException()) {
            if (current.getErrorCode() == 1062) return true;
        }
        return false;
    }

    private static boolean isForeignKeyReference(SQLException exception) {
        for (SQLException current = exception; current != null; current = current.getNextException()) {
            if (current.getErrorCode() == 1451) return true;
        }
        return false;
    }
}
