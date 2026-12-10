package com.foodmanagement.dao;

import com.foodmanagement.model.AccountSummary;
import com.foodmanagement.model.Role;
import com.foodmanagement.model.UserAccountDetails;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public interface AccountRepository {
    Optional<UserAccountDetails> findByUsername(String username) throws SQLException;

    Optional<UserAccountDetails> findById(long id) throws SQLException;

    List<AccountSummary> search(String text, String roleCode, Boolean active) throws SQLException;

    List<Role> findRoles() throws SQLException;

    boolean usernameExists(String username, Long exceptId) throws SQLException;

    void create(String username, String passwordHash, String fullName, long roleId) throws SQLException;

    void updateProfile(long id, String fullName, long roleId, long actorId) throws SQLException;

    boolean replacePassword(long id, String expectedHash, String newHash) throws SQLException;

    void resetPassword(long id, String passwordHash) throws SQLException;

    boolean setActive(long id, boolean active, long actorId) throws SQLException;
}
