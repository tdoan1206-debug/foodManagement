package com.foodmanagement.service;

import com.foodmanagement.dao.AccountRepository;
import com.foodmanagement.model.UserAccountDetails;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;

import java.sql.SQLException;

/** Shared authorization for sales and invoice history. */
public final class SalesAccess {
    private SalesAccess() { }

    public static UserSession require(AccountRepository accounts, SessionManager sessions) throws SQLException {
        UserSession session = sessions.requireSession();
        if (session.role() != RoleCode.ADMIN && session.role() != RoleCode.STAFF) {
            throw new SecurityException("Bạn không có quyền thực hiện nghiệp vụ bán hàng.");
        }
        UserAccountDetails current = accounts.findById(session.accountId()).orElse(null);
        if (current == null || !current.user().active()
                || !session.role().name().equals(current.role().code())) {
            sessions.endIfCurrent(session);
            throw new SecurityException("Tài khoản hoặc quyền truy cập đã thay đổi. Vui lòng đăng nhập lại.");
        }
        sessions.requireCurrent(session);
        return session;
    }
}
