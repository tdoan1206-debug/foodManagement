package com.foodmanagement.service;

import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

class AccountManagementServiceTest {
    private final PasswordHasher passwords = new PasswordHasher();

    @Test
    void adminCanManageAccountsAndStaffIsRejectedByService() throws Exception {
        var repository = new AuthenticationServiceTest.MemoryAccounts(passwords);
        repository.add(4, 1, "second_admin", "Admin@123", "Quản trị thứ hai", true);
        SessionManager sessions = new SessionManager();
        AccountManagementService manager = new AccountManagementService(repository, sessions, passwords);
        sessions.start(new UserSession(1, "admin", "Quản trị demo", RoleCode.ADMIN));

        manager.create("new_staff", "Nhân viên mới", "STAFF", "Initial@123", "Initial@123");
        assertThrows(BusinessException.class, () -> manager.create("new_staff", "Trùng tên", "STAFF", "Initial@123", "Initial@123"));
        assertThrows(BusinessException.class, () -> manager.create("bad_role", "Sai vai trò", "OWNER", "Initial@123", "Initial@123"));
        var created = manager.search("new_staff", "STAFF", true).getFirst();
        manager.update(created.id(), "Nhân viên cập nhật", "ADMIN");
        assertEquals("Nhân viên cập nhật", manager.search("new_staff", "ADMIN", true).getFirst().fullName());
        manager.resetPassword(created.id(), "Reset@1234", "Reset@1234");
        assertTrue(passwords.verify("Reset@1234", repository.findById(created.id()).orElseThrow().user().passwordHash()));
        manager.setActive(created.id(), false);
        assertTrue(manager.search("new_staff", "ADMIN", false).stream().anyMatch(row -> row.id() == created.id()));
        manager.setActive(created.id(), true);
        assertThrows(BusinessException.class, () -> manager.resetPassword(1, "Reset@1234", "Reset@1234"));
        assertThrows(BusinessException.class, () -> manager.setActive(1, false));
        assertThrows(BusinessException.class, () -> manager.update(1, "Quản trị demo", "STAFF"));

        sessions.end();
        sessions.start(new UserSession(2, "staff", "Nhân viên demo", RoleCode.STAFF));
        assertThrows(SecurityException.class, manager::roles);
        assertThrows(SecurityException.class, () -> manager.search("", null, null));
    }

    @Test
    void repositoryPolicyBlocksRemovingLastActiveAdmin() {
        var repository = new AuthenticationServiceTest.MemoryAccounts(passwords);
        SQLException inactive = assertThrows(SQLException.class,
                () -> repository.setActive(1, false, 2));
        assertEquals("45000", inactive.getSQLState());
        SQLException demote = assertThrows(SQLException.class,
                () -> repository.updateProfile(1, "Quản trị demo", 2, 2));
        assertEquals("45000", demote.getSQLState());
    }

    @Test
    void staleAdminSessionIsEndedWhenDatabaseRoleChanges() throws Exception {
        var repository = new AuthenticationServiceTest.MemoryAccounts(passwords);
        repository.add(4, 1, "second_admin", "Admin@123", "Quản trị thứ hai", true);
        SessionManager sessions = new SessionManager();
        sessions.start(new UserSession(1, "admin", "Quản trị demo", RoleCode.ADMIN));
        repository.updateProfile(1, "Quản trị demo", 2, 99);
        AccountManagementService manager = new AccountManagementService(repository, sessions, passwords);
        assertThrows(SecurityException.class, manager::roles);
        assertTrue(sessions.current().isEmpty());
    }

    @Test
    void staleAdminSessionIsEndedWhenAccountIsDisabled() throws Exception {
        var repository = new AuthenticationServiceTest.MemoryAccounts(passwords);
        repository.add(4, 1, "second_admin", "Admin@123", "Quản trị thứ hai", true);
        SessionManager oldSessions = new SessionManager();
        oldSessions.start(new UserSession(1, "admin", "Quản trị demo", RoleCode.ADMIN));
        AccountManagementService oldManager = new AccountManagementService(repository, oldSessions, passwords);

        SessionManager otherAdminSession = new SessionManager();
        otherAdminSession.start(new UserSession(4, "second_admin", "Quản trị thứ hai", RoleCode.ADMIN));
        AccountManagementService otherAdmin = new AccountManagementService(repository, otherAdminSession, passwords);
        otherAdmin.setActive(1, false);

        assertThrows(SecurityException.class, oldManager::roles);
        assertTrue(oldSessions.current().isEmpty());
    }
}
