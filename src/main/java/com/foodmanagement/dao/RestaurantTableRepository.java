package com.foodmanagement.dao;

import com.foodmanagement.model.RestaurantTable;
import com.foodmanagement.model.RestaurantTableStatus;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Read and validation queries used by restaurant table management. */
public interface RestaurantTableRepository {
    /** Returns active and inactive tables, ordered with active tables first and stable names within each group. */
    List<RestaurantTable> findAll() throws SQLException;

    Optional<RestaurantTable> findById(long id) throws SQLException;

    /** Searches by a name fragment and optionally filters by derived service status. */
    List<RestaurantTable> search(String name, RestaurantTableStatus status) throws SQLException;

    boolean hasOpenOrder(long tableId) throws SQLException;

    boolean hasOrderHistory(long tableId) throws SQLException;

    /** Uses the table-name column collation and may exclude the row being edited. */
    boolean nameExists(String name, Long exceptId) throws SQLException;

    /** Returns inactive tables that still have an OPEN order so callers can report the inconsistency. */
    List<RestaurantTable> findStatusInconsistencies() throws SQLException;

    long create(String name, int capacity, String note) throws SQLException;

    /** Updates descriptive fields only; it never changes activity or order relationships. */
    RestaurantTableUpdateResult updateDetails(long id, String name, int capacity, String note) throws SQLException;

    /**
     * Locks the table row before checking its OPEN orders. Order creation must lock this same row first,
     * verify that it is active, and insert its OPEN order in the same transaction.
     */
    RestaurantTableStateChangeResult deactivate(long id) throws SQLException;

    /** Uses the same table-row lock protocol as order creation and table deactivation. */
    RestaurantTableStateChangeResult activate(long id) throws SQLException;

    /** Locks the table row and preserves every historical order by refusing a referenced table deletion. */
    RestaurantTableDeleteResult deleteIfUnused(long id) throws SQLException;
}
