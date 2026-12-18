package com.foodmanagement.dao;

import com.foodmanagement.model.Category;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Persistence operations used by category management. */
public interface CategoryRepository {
    List<Category> findAll() throws SQLException;

    List<Category> findActive() throws SQLException;

    Optional<Category> findById(long id) throws SQLException;

    List<Category> search(String name, Boolean active) throws SQLException;

    boolean nameExists(String name, Long exceptId) throws SQLException;

    long create(String name, String description) throws SQLException;

    default long create(String name, String description, String imagePath) throws SQLException {
        return create(name, description);
    }

    boolean update(long id, String name, String description) throws SQLException;

    default boolean update(long id, String name, String description, String imagePath) throws SQLException {
        return update(id, name, description);
    }

    boolean setActive(long id, boolean active) throws SQLException;

    boolean hasFoods(long id) throws SQLException;

    boolean hasAvailableFoods(long id) throws SQLException;

    /** Locks the category row, checks its available foods and deactivates it in one transaction. */
    CategoryDeactivationResult deactivateIfNoAvailableFoods(long id) throws SQLException;

    boolean delete(long id) throws SQLException;
}
