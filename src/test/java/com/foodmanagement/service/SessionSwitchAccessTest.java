package com.foodmanagement.service;

import com.foodmanagement.dao.AccountRepository;
import com.foodmanagement.model.Role;
import com.foodmanagement.model.UserAccount;
import com.foodmanagement.model.UserAccountDetails;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class SessionSwitchAccessTest {
    @Test void delayedSalesAuthorizationCannotAuthorizeOrEndANewerSession() {
        for (boolean active : new boolean[]{true, false}) {
            var sessions = new SessionManager();
            var staff = new UserSession(2, "staff", "Staff", RoleCode.STAFF);
            sessions.start(new UserSession(1, "admin", "Admin", RoleCode.ADMIN));
            var accounts = switchingAccounts(sessions, staff, active);
            assertThrows(SecurityException.class, () -> SalesAccess.require(accounts, sessions));
            assertTrue(sessions.isCurrent(staff));
        }
    }

    @Test void delayedStatisticsAuthorizationCannotAuthorizeOrEndANewerSession() {
        for (boolean active : new boolean[]{true, false}) {
            var sessions = new SessionManager();
            var staff = new UserSession(2, "staff", "Staff", RoleCode.STAFF);
            sessions.start(new UserSession(1, "admin", "Admin", RoleCode.ADMIN));
            var accounts = switchingAccounts(sessions, staff, active);
            var statistics = new StatisticsService((period, granularity, limit) -> {
                fail("A stale session must not query statistics.");
                return null;
            }, accounts, sessions);
            assertThrows(SecurityException.class, () -> statistics.today(
                    com.foodmanagement.model.StatisticsGranularity.DAY, 5));
            assertTrue(sessions.isCurrent(staff));
        }
    }

    private static AccountRepository switchingAccounts(SessionManager sessions, UserSession replacement, boolean active) {
        return (AccountRepository) Proxy.newProxyInstance(AccountRepository.class.getClassLoader(),
                new Class<?>[]{AccountRepository.class}, (proxy, method, args) -> {
                    if (!method.getName().equals("findById")) throw new UnsupportedOperationException();
                    sessions.end();
                    sessions.start(replacement);
                    return Optional.of(new UserAccountDetails(
                            new UserAccount(1, 1, "admin", "", "Admin", active, null),
                            new Role(1, "ADMIN", "Admin")));
                });
    }
}
