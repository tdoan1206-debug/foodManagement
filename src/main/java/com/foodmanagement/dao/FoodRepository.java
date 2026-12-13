package com.foodmanagement.dao;

import com.foodmanagement.model.Food;
import com.foodmanagement.model.SalesMenuSnapshot;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Persistence operations used by food management. */
public interface FoodRepository {
    List<Food> findAll() throws SQLException;

    List<Food> findAvailable() throws SQLException;

    SalesMenuSnapshot findAvailableForSalesSnapshot() throws SQLException;

    Optional<Food> findById(long id) throws SQLException;

    List<Food> search(String name, Long categoryId, Boolean available) throws SQLException;

    boolean nameExists(String name, Long exceptId) throws SQLException;

    Food create(String name, long categoryId, Long promotionId, BigDecimal price,
                String description, String imagePath, boolean available) throws SQLException;

    Food update(long id, String name, long categoryId, Long promotionId, BigDecimal price,
                String description, String imagePath, boolean available) throws SQLException;

    Food setAvailable(long id, boolean available) throws SQLException;

    boolean hasOrderDetails(long id) throws SQLException;

    void delete(long id) throws SQLException;
}
