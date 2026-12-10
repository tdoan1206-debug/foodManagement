package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.model.AccountSummary;
import com.foodmanagement.model.Role;
import com.foodmanagement.model.UserAccount;
import com.foodmanagement.model.UserAccountDetails;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** JDBC access for login and account management. Mutating queries use prepared statements. */
public final class UserAccountDao implements AccountRepository {
    private static final String DETAILS_SELECT = "SELECT u.id, u.role_id, u.username, u.password_hash, "
            + "u.full_name, u.is_active, u.created_at, r.id AS joined_role_id, r.code, r.name "
            + "FROM users u JOIN roles r ON r.id = u.role_id ";

    @Override
    public Optional<UserAccountDetails> findByUsername(String username) throws SQLException {
        return findDetails("WHERE u.username = ?", username);
    }

    @Override
    public Optional<UserAccountDetails> findById(long id) throws SQLException {
        return findDetails("WHERE u.id = ?", id);
    }

    private Optional<UserAccountDetails> findDetails(String predicate, Object value) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(DETAILS_SELECT + predicate)) {
            if (value instanceof String text) statement.setString(1, text);
            else statement.setLong(1, (Long) value);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) return Optional.empty();
                Timestamp createdAt = resultSet.getTimestamp("created_at");
                UserAccount user = new UserAccount(resultSet.getLong("id"), resultSet.getLong("role_id"),
                        resultSet.getString("username"), resultSet.getString("password_hash"),
                        resultSet.getString("full_name"), resultSet.getBoolean("is_active"),
                        createdAt == null ? null : createdAt.toLocalDateTime());
                Role role = new Role(resultSet.getLong("joined_role_id"), resultSet.getString("code"),
                        resultSet.getString("name"));
                return Optional.of(new UserAccountDetails(user, role));
            }
        }
    }

    @Override
    public List<AccountSummary> search(String text, String roleCode, Boolean active) throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT u.id,u.username,u.full_name,u.role_id,r.code,r.name,"
                + "u.is_active,u.created_at FROM users u JOIN roles r ON r.id=u.role_id WHERE 1=1");
        List<Object> parameters = new ArrayList<>();
        if (text != null && !text.isBlank()) {
            sql.append(" AND (LOWER(u.username) LIKE ? OR LOWER(u.full_name) LIKE ?)");
            String pattern = "%" + text.trim().toLowerCase(Locale.ROOT) + "%";
            parameters.add(pattern);
            parameters.add(pattern);
        }
        if (roleCode != null && !roleCode.isBlank()) {
            sql.append(" AND r.code = ?");
            parameters.add(roleCode);
        }
        if (active != null) {
            sql.append(" AND u.is_active = ?");
            parameters.add(active);
        }
        sql.append(" ORDER BY u.username");
        List<AccountSummary> accounts = new ArrayList<>();
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            for (int index = 0; index < parameters.size(); index++) {
                Object parameter = parameters.get(index);
                if (parameter instanceof String value) statement.setString(index + 1, value);
                else statement.setBoolean(index + 1, (Boolean) parameter);
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    Timestamp createdAt = resultSet.getTimestamp("created_at");
                    accounts.add(new AccountSummary(resultSet.getLong("id"), resultSet.getString("username"),
                            resultSet.getString("full_name"), resultSet.getLong("role_id"), resultSet.getString("code"),
                            resultSet.getString("name"), resultSet.getBoolean("is_active"),
                            createdAt == null ? null : createdAt.toLocalDateTime()));
                }
            }
        }
        return List.copyOf(accounts);
    }

    @Override
    public List<Role> findRoles() throws SQLException {
        List<Role> roles = new ArrayList<>();
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT id,code,name FROM roles WHERE code IN ('ADMIN','STAFF') ORDER BY id");
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) roles.add(new Role(resultSet.getLong("id"), resultSet.getString("code"),
                    resultSet.getString("name")));
        }
        return List.copyOf(roles);
    }

    @Override
    public boolean usernameExists(String username, Long exceptId) throws SQLException {
        String sql = "SELECT 1 FROM users WHERE username=?" + (exceptId == null ? "" : " AND id<>?") + " LIMIT 1";
        try (Connection connection = DatabaseConnection.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            if (exceptId != null) statement.setLong(2, exceptId);
            try (ResultSet resultSet = statement.executeQuery()) { return resultSet.next(); }
        }
    }

    @Override
    public void create(String username, String passwordHash, String fullName, long roleId) throws SQLException {
        inTransaction(connection -> {
            long adminRoleId = lockAdminRole(connection);
            validateRole(connection, roleId);
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO users(role_id,username,password_hash,full_name,is_active) VALUES(?,?,?,?,TRUE)")) {
                statement.setLong(1, roleId);
                statement.setString(2, username);
                statement.setString(3, passwordHash);
                statement.setString(4, fullName);
                statement.executeUpdate();
            }
            if (roleId == adminRoleId) ensureActiveAdminExists(connection, adminRoleId);
            return null;
        });
    }

    @Override
    public void updateProfile(long id, String fullName, long roleId, long actorId) throws SQLException {
        inTransaction(connection -> {
            long adminRoleId = lockAdminRole(connection);
            validateRole(connection, roleId);
            ExistingAccount existing = lockAccount(connection, id);
            if (id == actorId && existing.roleId != roleId) {
                throw policyError("Không thể tự thay đổi vai trò của tài khoản đang đăng nhập.");
            }
            if (existing.active && existing.roleId == adminRoleId && roleId != adminRoleId) {
                ensureOtherActiveAdminExists(connection, adminRoleId, id);
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE users SET full_name=?,role_id=? WHERE id=?")) {
                statement.setString(1, fullName);
                statement.setLong(2, roleId);
                statement.setLong(3, id);
                if (statement.executeUpdate() != 1) throw policyError("Không tìm thấy tài khoản.");
            }
            ensureActiveAdminExists(connection, adminRoleId);
            return null;
        });
    }

    @Override
    public boolean replacePassword(long id, String expectedHash, String newHash) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE users SET password_hash=? WHERE id=? AND password_hash=? AND is_active=TRUE")) {
            statement.setString(1, newHash);
            statement.setLong(2, id);
            statement.setString(3, expectedHash);
            return statement.executeUpdate() == 1;
        }
    }

    @Override
    public void resetPassword(long id, String passwordHash) throws SQLException {
        try (Connection connection = DatabaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE users SET password_hash=? WHERE id=?")) {
            statement.setString(1, passwordHash);
            statement.setLong(2, id);
            if (statement.executeUpdate() != 1) throw policyError("Tài khoản không tồn tại hoặc đã bị vô hiệu hóa.");
        }
    }

    @Override
    public boolean setActive(long id, boolean active, long actorId) throws SQLException {
        return inTransaction(connection -> {
            long adminRoleId = lockAdminRole(connection);
            ExistingAccount existing = lockAccount(connection, id);
            if (id == actorId && !active) throw policyError("Không thể vô hiệu hóa tài khoản đang đăng nhập.");
            if (existing.active && existing.roleId == adminRoleId && !active) {
                ensureOtherActiveAdminExists(connection, adminRoleId, id);
            }
            try (PreparedStatement statement = connection.prepareStatement("UPDATE users SET is_active=? WHERE id=?")) {
                statement.setBoolean(1, active);
                statement.setLong(2, id);
                if (statement.executeUpdate() != 1) return false;
            }
            ensureActiveAdminExists(connection, adminRoleId);
            return true;
        });
    }

    private long lockAdminRole(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT id FROM roles WHERE code='ADMIN' FOR UPDATE");
             ResultSet resultSet = statement.executeQuery()) {
            if (!resultSet.next()) throw policyError("Vai trò quản trị chưa được cấu hình.");
            return resultSet.getLong(1);
        }
    }

    private void validateRole(Connection connection, long roleId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM roles WHERE id=? AND code IN ('ADMIN','STAFF')")) {
            statement.setLong(1, roleId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) throw policyError("Vai trò được chọn không hợp lệ.");
            }
        }
    }

    private ExistingAccount lockAccount(Connection connection, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT role_id,is_active FROM users WHERE id=? FOR UPDATE")) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) throw policyError("Không tìm thấy tài khoản.");
                return new ExistingAccount(resultSet.getLong(1), resultSet.getBoolean(2));
            }
        }
    }

    private void ensureOtherActiveAdminExists(Connection connection, long adminRoleId, long excludedId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(*) FROM users WHERE role_id=? AND is_active=TRUE AND id<>?")) {
            statement.setLong(1, adminRoleId);
            statement.setLong(2, excludedId);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                if (resultSet.getLong(1) == 0) throw policyError("Không thể bỏ quản trị viên hoạt động cuối cùng.");
            }
        }
    }

    private void ensureActiveAdminExists(Connection connection, long adminRoleId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(*) FROM users WHERE role_id=? AND is_active=TRUE")) {
            statement.setLong(1, adminRoleId);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                if (resultSet.getLong(1) == 0) throw policyError("Hệ thống phải có ít nhất một quản trị viên hoạt động.");
            }
        }
    }

    private <T> T inTransaction(SqlWork<T> work) throws SQLException {
        try (Connection connection = DatabaseConnection.open()) {
            connection.setAutoCommit(false);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException exception) {
                try { connection.rollback(); } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }
                throw exception;
            }
        }
    }

    private static SQLException policyError(String message) {
        return new SQLException(message, "45000");
    }

    private record ExistingAccount(long roleId, boolean active) { }

    @FunctionalInterface
    private interface SqlWork<T> { T run(Connection connection) throws SQLException; }
}
