package com.foodmanagement.service;

import com.foodmanagement.dao.AccountRepository;
import com.foodmanagement.model.AccountSummary;
import com.foodmanagement.model.Role;
import com.foodmanagement.model.UserAccountDetails;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;

import java.sql.SQLException;
import java.util.List;

public final class AccountManagementService {
    private final AccountRepository accounts;
    private final SessionManager sessions;
    private final PasswordHasher passwords;

    public AccountManagementService(AccountRepository accounts, SessionManager sessions, PasswordHasher passwords) {
        this.accounts = accounts;
        this.sessions = sessions;
        this.passwords = passwords;
    }

    public List<AccountSummary> search(String text, String roleCode, Boolean active) throws SQLException {
        requireActiveAdmin();
        if (roleCode != null && !roleCode.isBlank()) RoleCode.from(roleCode);
        return accounts.search(text, roleCode, active);
    }

    public List<Role> roles() throws SQLException {
        requireActiveAdmin();
        return accounts.findRoles();
    }

    public void create(String username, String fullName, String roleCode,
                       String password, String confirmation) throws SQLException {
        requireActiveAdmin();
        String validUsername = validateUsername(username);
        String validName = validateFullName(fullName);
        long roleId = roleId(roleCode);
        AuthenticationService.validatePasswordPair(password, confirmation);
        if (accounts.usernameExists(validUsername, null)) throw new BusinessException("Tên đăng nhập đã được sử dụng.");
        try {
            accounts.create(validUsername, passwords.hash(password), validName, roleId);
        } catch (SQLException exception) {
            if ("23000".equals(exception.getSQLState())) throw new BusinessException("Tên đăng nhập đã được sử dụng.");
            if ("45000".equals(exception.getSQLState())) throw new BusinessException(exception.getMessage());
            throw exception;
        }
    }

    public void update(long id, String fullName, String roleCode) throws SQLException {
        UserSession actor = requireActiveAdmin();
        String validName = validateFullName(fullName);
        long roleId = roleId(roleCode);
        try {
            accounts.updateProfile(id, validName, roleId, actor.accountId());
        } catch (SQLException exception) {
            if ("45000".equals(exception.getSQLState())) throw new BusinessException(exception.getMessage());
            throw exception;
        }
    }

    public void resetPassword(long id, String password, String confirmation) throws SQLException {
        UserSession actor = requireActiveAdmin();
        if (id == actor.accountId()) {
            throw new BusinessException("Hãy dùng chức năng Đổi mật khẩu để cập nhật mật khẩu của chính bạn.");
        }
        AuthenticationService.validatePasswordPair(password, confirmation);
        accounts.resetPassword(id, passwords.hash(password));
    }

    public void setActive(long id, boolean active) throws SQLException {
        UserSession actor = requireActiveAdmin();
        try {
            if (!accounts.setActive(id, active, actor.accountId())) throw new BusinessException("Không tìm thấy tài khoản.");
        } catch (SQLException exception) {
            if ("45000".equals(exception.getSQLState())) throw new BusinessException(exception.getMessage());
            throw exception;
        }
    }

    private UserSession requireActiveAdmin() throws SQLException {
        UserSession session = sessions.requireSession();
        if (session.role() != RoleCode.ADMIN) throw new SecurityException("Bạn không có quyền quản lý tài khoản.");
        UserAccountDetails current = accounts.findById(session.accountId()).orElse(null);
        if (current == null || !current.user().active() || !RoleCode.ADMIN.name().equals(current.role().code())) {
            sessions.endIfCurrent(session);
            throw new SecurityException("Quyền quản trị đã thay đổi. Vui lòng đăng nhập lại.");
        }
        sessions.requireCurrent(session);
        return session;
    }

    private long roleId(String code) throws SQLException {
        RoleCode roleCode;
        try {
            roleCode = RoleCode.from(code);
        } catch (IllegalArgumentException exception) {
            throw new BusinessException("Vai trò được chọn không hợp lệ.");
        }
        return accounts.findRoles().stream().filter(role -> role.code().equals(roleCode.name()))
                .mapToLong(Role::id).findFirst()
                .orElseThrow(() -> new BusinessException("Vai trò được chọn không tồn tại."));
    }

    private static String validateUsername(String username) {
        String value = username == null ? "" : username.trim();
        if (value.length() < 3 || value.length() > 50 || value.chars().anyMatch(Character::isWhitespace)) {
            throw new BusinessException("Tên đăng nhập cần dài từ 3 đến 50 ký tự và không chứa khoảng trắng.");
        }
        return value;
    }

    private static String validateFullName(String fullName) {
        String value = fullName == null ? "" : fullName.trim();
        if (value.isEmpty() || value.length() > 100) throw new BusinessException("Tên hiển thị là bắt buộc và tối đa 100 ký tự.");
        return value;
    }
}
