package com.foodmanagement.dao;

import com.foodmanagement.model.Promotion;
import com.foodmanagement.model.PromotionCatalogSnapshot;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Persistence operations used by promotion and food management. */
public interface PromotionRepository {
    List<Promotion> findAll() throws SQLException;

    default PromotionCatalogSnapshot findAllSnapshot() throws SQLException {
        return new PromotionCatalogSnapshot(findAll(), LocalDateTime.now());
    }

    List<Promotion> findUsableNow() throws SQLException;

    Optional<Promotion> findById(long id) throws SQLException;

    boolean isUsableNow(long id) throws SQLException;

    boolean nameExists(String name, Long exceptId) throws SQLException;

    long create(String name, BigDecimal discountPercent, LocalDateTime startsAt,
                LocalDateTime endsAt, boolean active) throws SQLException;

    boolean update(long id, String name, BigDecimal discountPercent, LocalDateTime startsAt,
                   LocalDateTime endsAt, boolean active) throws SQLException;

    boolean setActive(long id, boolean active) throws SQLException;

    boolean hasFoods(long id) throws SQLException;

    /** Locks the promotion, checks current food references, and lets the FK guard concurrent references. */
    PromotionDeleteResult deleteIfUnreferenced(long id) throws SQLException;
}
