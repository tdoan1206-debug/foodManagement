package com.foodmanagement.service;

import com.foodmanagement.dao.AccountRepository;
import com.foodmanagement.model.AccountSummary;
import com.foodmanagement.model.Role;
import com.foodmanagement.model.UserAccount;
import com.foodmanagement.model.UserAccountDetails;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class AuthenticationServiceTest {
    private final PasswordHasher passwords = new PasswordHasher();

    @Test
    void adminAndStaffLoginAndGenericFailures() throws Exception {
        MemoryAccounts repository = new MemoryAccounts(passwords);
        SessionManager sessions = new SessionManager();
        AuthenticationService auth = new AuthenticationService(repository, sessions, passwords);

        UserSession admin = auth.login("admin", "Admin@123");
        assertEquals(RoleCode.ADMIN, admin.role());
        assertEquals(List.of("accountId", "username", "fullName", "role"),
                Arrays.stream(admin.getClass().getRecordComponents()).map(component -> component.getName()).toList());
        auth.logout();

        UserSession staff = auth.login("staff", "Staff@123");
        assertEquals(RoleCode.STAFF, staff.role());
        auth.logout();

        BusinessException wrongPassword = assertThrows(BusinessException.class, () -> auth.login("admin", "bad"));
        BusinessException missingUser = assertThrows(BusinessException.class, () -> auth.login("missing", "bad"));
        assertEquals(wrongPassword.getMessage(), missingUser.getMessage());
        assertThrows(BusinessException.class, () -> auth.login("locked", "Locked@123"));
        assertThrows(BusinessException.class, () -> auth.login(" ", "Admin@123"));
    }

    @Test
    void passwordChangeChecksCurrentConfirmationAndReplacesHash() throws Exception {
        MemoryAccounts repository = new MemoryAccounts(passwords);
        SessionManager sessions = new SessionManager();
        AuthenticationService auth = new AuthenticationService(repository, sessions, passwords);
        auth.login("staff", "Staff@123");
        assertThrows(BusinessException.class, () -> auth.changeOwnPassword("wrong", "Newpass@1", "Newpass@1"));
        assertThrows(BusinessException.class, () -> auth.changeOwnPassword("Staff@123", "Newpass@1", "Otherpass@1"));
        auth.changeOwnPassword("Staff@123", "Newpass@1", "Newpass@1");
        auth.logout();
        assertThrows(BusinessException.class, () -> auth.login("staff", "Staff@123"));
        assertEquals(RoleCode.STAFF, auth.login("staff", "Newpass@1").role());
    }

    @Test
    void passwordChangeInvalidatesSessionWhenAccountWasDisabledOrRoleChanged() throws Exception {
        MemoryAccounts disabledRepository = new MemoryAccounts(passwords);
        SessionManager disabledSessions = new SessionManager();
        AuthenticationService disabledAuth = new AuthenticationService(disabledRepository, disabledSessions, passwords);
        disabledAuth.login("staff", "Staff@123");
        disabledRepository.setActive(2, false, 1);

        assertThrows(BusinessException.class,
                () -> disabledAuth.changeOwnPassword("Staff@123", "Newpass@1", "Newpass@1"));
        assertTrue(disabledSessions.current().isEmpty(), "A disabled account must lose its old session");

        MemoryAccounts changedRoleRepository = new MemoryAccounts(passwords);
        SessionManager changedRoleSessions = new SessionManager();
        AuthenticationService changedRoleAuth = new AuthenticationService(changedRoleRepository,
                changedRoleSessions, passwords);
        changedRoleAuth.login("staff", "Staff@123");
        changedRoleRepository.updateProfile(2, "Nhân viên demo", 1, 1);

        assertThrows(BusinessException.class,
                () -> changedRoleAuth.changeOwnPassword("Staff@123", "Newpass@1", "Newpass@1"));
        assertTrue(changedRoleSessions.current().isEmpty(), "A role change must invalidate the old session");
    }

    @Test
    void databaseFailuresRemainDistinctFromAuthenticationFailures() {
        MemoryAccounts repository = new MemoryAccounts(passwords) {
            @Override public Optional<UserAccountDetails> findByUsername(String username) throws SQLException {
                throw new SQLException("database unavailable", "08001");
            }
        };
        AuthenticationService auth = new AuthenticationService(repository, new SessionManager(), passwords);
        SQLException error = assertThrows(SQLException.class, () -> auth.login("admin", "Admin@123"));
        assertEquals("08001", error.getSQLState());
    }

    static class MemoryAccounts implements AccountRepository {
        final Map<Long, UserAccountDetails> rows = new LinkedHashMap<>();
        final List<Role> roles = List.of(new Role(1, "ADMIN", "Quản trị viên"), new Role(2, "STAFF", "Nhân viên"));
        final PasswordHasher passwords;

        MemoryAccounts(PasswordHasher passwords) {
            this.passwords = passwords;
            add(1, 1, "admin", "Admin@123", "Quản trị demo", true);
            add(2, 2, "staff", "Staff@123", "Nhân viên demo", true);
            add(3, 2, "locked", "Locked@123", "Tài khoản khóa", false);
        }

        void add(long id, long role, String username, String password, String name, boolean active) {
            Role value = roles.stream().filter(item -> item.id() == role).findFirst().orElseThrow();
            rows.put(id, new UserAccountDetails(new UserAccount(id, role, username, passwords.hash(password), name,
                    active, LocalDateTime.now()), value));
        }

        @Override public Optional<UserAccountDetails> findByUsername(String username) throws SQLException {
            return rows.values().stream().filter(value -> value.user().username().equalsIgnoreCase(username)).findFirst();
        }
        @Override public Optional<UserAccountDetails> findById(long id) { return Optional.ofNullable(rows.get(id)); }
        @Override public List<AccountSummary> search(String text, String roleCode, Boolean active) {
            return rows.values().stream().filter(value -> active == null || value.user().active() == active)
                    .filter(value -> roleCode == null || value.role().code().equals(roleCode))
                    .filter(value -> text == null || value.user().username().contains(text) || value.user().fullName().contains(text))
                    .map(value -> new AccountSummary(value.user().id(), value.user().username(), value.user().fullName(),
                            value.role().id(), value.role().code(), value.role().name(), value.user().active(),
                            value.user().createdAt())).toList();
        }
        @Override public List<Role> findRoles() { return roles; }
        @Override public boolean usernameExists(String username, Long exceptId) {
            return rows.values().stream().anyMatch(value -> value.user().username().equalsIgnoreCase(username)
                    && (exceptId == null || value.user().id() != exceptId));
        }
        @Override public void create(String username, String hash, String name, long roleId) throws SQLException {
            if (usernameExists(username, null)) throw new SQLException("duplicate", "23000");
            Role role = roles.stream().filter(value -> value.id() == roleId).findFirst().orElseThrow();
            long id = rows.keySet().stream().mapToLong(Long::longValue).max().orElse(0) + 1;
            rows.put(id, new UserAccountDetails(new UserAccount(id, roleId, username, hash, name, true,
                    LocalDateTime.now()), role));
        }
        @Override public void updateProfile(long id, String name, long roleId, long actorId) throws SQLException {
            UserAccountDetails current = rows.get(id);
            if (id == actorId && current.user().roleId() != roleId) throw new SQLException("self role", "45000");
            long adminCount = rows.values().stream().filter(value -> value.user().active() && value.role().code().equals("ADMIN")).count();
            if (current.user().active() && current.role().code().equals("ADMIN") && roleId != 1 && adminCount <= 1)
                throw new SQLException("last admin", "45000");
            Role role = roles.stream().filter(value -> value.id() == roleId).findFirst().orElseThrow();
            UserAccount user = current.user();
            rows.put(id, new UserAccountDetails(new UserAccount(id, roleId, user.username(), user.passwordHash(), name,
                    user.active(), user.createdAt()), role));
        }
        @Override public boolean replacePassword(long id, String expected, String hash) {
            UserAccountDetails current = rows.get(id);
            if (current == null || !current.user().active() || !current.user().passwordHash().equals(expected)) return false;
            UserAccount u=current.user(); rows.put(id,new UserAccountDetails(new UserAccount(id,u.roleId(),u.username(),hash,u.fullName(),u.active(),u.createdAt()),current.role())); return true;
        }
        @Override public void resetPassword(long id, String hash) {
            UserAccountDetails current=rows.get(id); UserAccount u=current.user();
            rows.put(id,new UserAccountDetails(new UserAccount(id,u.roleId(),u.username(),hash,u.fullName(),u.active(),u.createdAt()),current.role()));
        }
        @Override public boolean setActive(long id, boolean active, long actorId) throws SQLException {
            UserAccountDetails current=rows.get(id); if(current==null)return false;
            if(id==actorId && !active) throw new SQLException("self deactivate","45000");
            long count=rows.values().stream().filter(value->value.user().active()&&value.role().code().equals("ADMIN")).count();
            if(current.user().active()&&!active&&current.role().code().equals("ADMIN")&&count<=1) throw new SQLException("last admin","45000");
            UserAccount u=current.user(); rows.put(id,new UserAccountDetails(new UserAccount(id,u.roleId(),u.username(),u.passwordHash(),u.fullName(),active,u.createdAt()),current.role())); return true;
        }
    }
}
