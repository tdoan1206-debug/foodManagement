package com.foodmanagement.dao;

import com.foodmanagement.model.Promotion;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Read-only promotion queries used by food management. */
public interface PromotionRepository {
    List<Promotion> findAll() throws SQLException;

    List<Promotion> findUsableNow() throws SQLException;

    Optional<Promotion> findById(long id) throws SQLException;

    boolean isUsableNow(long id) throws SQLException;
}
