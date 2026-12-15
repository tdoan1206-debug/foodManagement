package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.model.AccountSummary;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.service.AccountManagementService;
import com.foodmanagement.service.AuthenticationService;
import com.foodmanagement.service.BusinessException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AuthenticationIntegrationTest {
    private String testUsername;

    @AfterEach
    void removeOnlyThisTestAccount() throws SQLException {
        if (testUsername == null) return;
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM users WHERE username=? AND username LIKE 'testday3_%'")) {
            statement.setString(1, testUsername);
            statement.executeUpdate();
        }
    }

    @Test
    void adminStaffAccountLifecycleAndPasswordFlowsUseMySql() throws Exception {
        Assumptions.assumeTrue(Boolean.getBoolean("foodmanagement.integrationTest")
                        && com.foodmanagement.config.TestDatabaseSettings.isConfigured(),
                "NOT TESTED: enable integration tests and configure local database.properties");

        UserAccountDao dao = new UserAccountDao();
        PasswordHasher passwords = new PasswordHasher();
        SessionManager adminSession = new SessionManager();
        AuthenticationService adminAuth = new AuthenticationService(dao, adminSession, passwords);
        AccountManagementService manager = new AccountManagementService(dao, adminSession, passwords);
        assertEquals("ADMIN", adminAuth.login("admin", "Demo@123").role().name());
        assertTrue(manager.search("admin", "ADMIN", true).stream().anyMatch(row -> row.username().equals("admin")));
        adminAuth.logout();
        SessionManager seededStaffSession = new SessionManager();
        assertEquals("STAFF", new AuthenticationService(dao, seededStaffSession, passwords)
                .login("nhanvien1", "Demo@123").role().name());

        testUsername = "testday3_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        adminAuth.login("admin", "Demo@123");
        manager.create(testUsername, "Tài khoản kiểm thử", "STAFF", "Initial@123", "Initial@123");
        assertThrows(BusinessException.class,
                () -> manager.create(testUsername, "Trùng username", "STAFF", "Initial@123", "Initial@123"));
        AccountSummary account = manager.search(testUsername, "STAFF", true).stream().findFirst().orElseThrow();
        assertEquals(testUsername, account.username());

        adminAuth.logout();
        SessionManager staffSession = new SessionManager();
        AuthenticationService staffAuth = new AuthenticationService(dao, staffSession, passwords);
        assertEquals("STAFF", staffAuth.login(testUsername, "Initial@123").role().name());
        AccountManagementService staffManager = new AccountManagementService(dao, staffSession, passwords);
        assertThrows(SecurityException.class, () -> staffManager.search("", null, null));
        staffAuth.changeOwnPassword("Initial@123", "Updated@123", "Updated@123");
        staffAuth.logout();
        assertThrows(BusinessException.class, () -> staffAuth.login(testUsername, "Initial@123"));
        staffAuth.login(testUsername, "Updated@123");
        staffAuth.logout();

        adminAuth.login("admin", "Demo@123");
        manager.update(account.id(), "Tên đã cập nhật", "STAFF");
        manager.resetPassword(account.id(), "Reset@1234", "Reset@1234");
        adminAuth.logout();
        staffAuth.login(testUsername, "Reset@1234");
        staffAuth.logout();

        adminAuth.login("admin", "Demo@123");
        manager.setActive(account.id(), false);
        assertThrows(BusinessException.class, () -> staffAuth.login(testUsername, "Reset@1234"));
        manager.setActive(account.id(), true);
        adminAuth.logout();
        assertEquals(1, dao.search(testUsername, "STAFF", true).size());
    }

    @Test
    void disablingTemporaryStaffInvalidatesItsExistingSession() throws Exception {
        Assumptions.assumeTrue(Boolean.getBoolean("foodmanagement.integrationTest")
                        && com.foodmanagement.config.TestDatabaseSettings.isConfigured(),
                "NOT TESTED: enable integration tests and configure local database.properties");

        UserAccountDao dao = new UserAccountDao();
        PasswordHasher passwords = new PasswordHasher();
        SessionManager adminSession = new SessionManager();
        AuthenticationService adminAuth = new AuthenticationService(dao, adminSession, passwords);
        AccountManagementService manager = new AccountManagementService(dao, adminSession, passwords);
        adminAuth.login("admin", "Demo@123");
        testUsername = "testday3_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        manager.create(testUsername, "Nhân viên phiên cũ", "STAFF", "Initial@123", "Initial@123");
        adminAuth.logout();

        SessionManager staffSession = new SessionManager();
        AuthenticationService staffAuth = new AuthenticationService(dao, staffSession, passwords);
        staffAuth.login(testUsername, "Initial@123");
        adminAuth.login("admin", "Demo@123");
        manager.setActive(dao.search(testUsername, "STAFF", true).getFirst().id(), false);

        assertThrows(BusinessException.class,
                () -> staffAuth.changeOwnPassword("Initial@123", "Changed@123", "Changed@123"));
        assertTrue(staffSession.current().isEmpty());
    }

    @Test
    void roleChangeInvalidatesExistingAdminSession() throws Exception {
        Assumptions.assumeTrue(Boolean.getBoolean("foodmanagement.integrationTest")
                        && com.foodmanagement.config.TestDatabaseSettings.isConfigured(),
                "NOT TESTED: enable integration tests and configure local database.properties");

        UserAccountDao dao = new UserAccountDao();
        PasswordHasher passwords = new PasswordHasher();
        SessionManager ownerSession = new SessionManager();
        AuthenticationService ownerAuth = new AuthenticationService(dao, ownerSession, passwords);
        AccountManagementService ownerManager = new AccountManagementService(dao, ownerSession, passwords);
        ownerAuth.login("admin", "Demo@123");
        testUsername = "testday3_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        ownerManager.create(testUsername, "Quản trị phiên cũ", "ADMIN", "Initial@123", "Initial@123");
        AccountSummary temporaryAdmin = ownerManager.search(testUsername, "ADMIN", true).getFirst();

        SessionManager oldSession = new SessionManager();
        AuthenticationService oldAuth = new AuthenticationService(dao, oldSession, passwords);
        AccountManagementService oldManager = new AccountManagementService(dao, oldSession, passwords);
        oldAuth.login(testUsername, "Initial@123");
        ownerManager.update(temporaryAdmin.id(), "Quản trị phiên cũ", "STAFF");

        assertThrows(SecurityException.class, oldManager::roles);
        assertTrue(oldSession.current().isEmpty());
    }
}
