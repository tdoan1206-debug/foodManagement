package com.foodmanagement.service;

import com.foodmanagement.dao.AccountRepository;
import com.foodmanagement.model.UserAccountDetails;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;

import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.Optional;

public final class AuthenticationService {
    private static final String LOGIN_FAILURE = "Tên đăng nhập hoặc mật khẩu không chính xác.";
    private final AccountRepository accounts;
    private final SessionManager sessions;
    private final PasswordHasher passwords;

    public AuthenticationService(AccountRepository accounts, SessionManager sessions, PasswordHasher passwords) {
        this.accounts = accounts;
        this.sessions = sessions;
        this.passwords = passwords;
    }

    public UserSession login(String username, String password) throws SQLException {
        String normalizedUsername = username == null ? "" : username.trim();
        if (normalizedUsername.isEmpty() || normalizedUsername.length() > 50 || password == null
                || password.getBytes(StandardCharsets.UTF_8).length > PasswordHasher.MAX_BCRYPT_BYTES) {
            throw new BusinessException(LOGIN_FAILURE);
        }
        Optional<UserAccountDetails> match = accounts.findByUsername(normalizedUsername);
        if (match.isEmpty() || !match.get().user().active()
                || !passwords.verify(password, match.get().user().passwordHash())) {
            throw new BusinessException(LOGIN_FAILURE);
        }
        UserAccountDetails details = match.get();
        RoleCode role;
        try {
            role = RoleCode.from(details.role().code());
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(LOGIN_FAILURE);
        }
        UserSession session = new UserSession(details.user().id(), details.user().username(),
                details.user().fullName(), role);
        sessions.start(session);
        return session;
    }

    public void logout() {
        sessions.end();
    }

    public void changeOwnPassword(String currentPassword, String newPassword, String confirmation)
            throws SQLException {
        UserSession session = sessions.requireSession();
        validatePasswordPair(newPassword, confirmation);
        UserAccountDetails details = accounts.findById(session.accountId()).orElse(null);
        if (details == null || !details.user().active()) {
            sessions.endIfCurrent(session);
            throw new BusinessException("Tài khoản không còn hoạt động. Vui lòng đăng nhập lại.");
        }
        RoleCode currentRole;
        try {
            currentRole = RoleCode.from(details.role().code());
        } catch (IllegalArgumentException exception) {
            sessions.endIfCurrent(session);
            throw new BusinessException("Quyền tài khoản đã thay đổi. Vui lòng đăng nhập lại.");
        }
        if (currentRole != session.role()) {
            sessions.endIfCurrent(session);
            throw new BusinessException("Quyền tài khoản đã thay đổi. Vui lòng đăng nhập lại.");
        }
        if (!passwords.verify(currentPassword, details.user().passwordHash())) {
            throw new BusinessException("Mật khẩu hiện tại không chính xác.");
        }
        if (passwords.verify(newPassword, details.user().passwordHash())) {
            throw new BusinessException("Mật khẩu mới phải khác mật khẩu hiện tại.");
        }
        String newHash = passwords.hash(newPassword);
        sessions.requireCurrent(session);
        if (!accounts.replacePassword(session.accountId(), details.user().passwordHash(), newHash)) {
            throw new BusinessException("Tài khoản vừa thay đổi. Hãy đăng nhập lại rồi thử lại.");
        }
    }

    static void validatePasswordPair(String password, String confirmation) {
        PasswordHasher.validateNewPassword(password);
        if (!password.equals(confirmation)) throw new BusinessException("Mật khẩu xác nhận không khớp.");
    }
}
