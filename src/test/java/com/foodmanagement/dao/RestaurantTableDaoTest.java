package com.foodmanagement.dao;

import com.foodmanagement.model.RestaurantTable;
import com.foodmanagement.model.RestaurantTableStatus;
import org.junit.jupiter.api.Test;

import javax.sql.rowset.CachedRowSet;
import javax.sql.rowset.RowSetMetaDataImpl;
import javax.sql.rowset.RowSetProvider;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RestaurantTableDaoTest {
    @Test
    void mapsTableColumnsAndOpenOrderCountFromResultSet() throws SQLException {
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 12, 10, 15);
        try (CachedRowSet row = row(42, "Bàn mẫu", 6, null, false, 1, createdAt)) {
            assertTrue(row.next());

            RestaurantTable table = RestaurantTableDao.map(row);

            assertEquals(42, table.id());
            assertEquals("Bàn mẫu", table.name());
            assertEquals(6, table.capacity());
            assertNull(table.note());
            assertEquals(createdAt, table.createdAt());
            assertEquals(RestaurantTableStatus.INACTIVE, table.serviceStatus());
            assertTrue(table.hasInactiveOpenOrder());
        }
    }

    private static CachedRowSet row(long id, String name, int capacity, String note, boolean active,
                                    long openOrderCount, LocalDateTime createdAt) throws SQLException {
        CachedRowSet row = RowSetProvider.newFactory().createCachedRowSet();
        RowSetMetaDataImpl metadata = new RowSetMetaDataImpl();
        metadata.setColumnCount(7);
        column(metadata, 1, "id", Types.BIGINT);
        column(metadata, 2, "table_name", Types.VARCHAR);
        column(metadata, 3, "capacity", Types.INTEGER);
        column(metadata, 4, "note", Types.VARCHAR);
        column(metadata, 5, "is_active", Types.BOOLEAN);
        column(metadata, 6, "created_at", Types.TIMESTAMP);
        column(metadata, 7, "open_order_count", Types.BIGINT);
        row.setMetaData(metadata);
        row.moveToInsertRow();
        row.updateLong(1, id);
        row.updateString(2, name);
        row.updateInt(3, capacity);
        if (note == null) row.updateNull(4);
        else row.updateString(4, note);
        row.updateBoolean(5, active);
        row.updateTimestamp(6, Timestamp.valueOf(createdAt));
        row.updateLong(7, openOrderCount);
        row.insertRow();
        row.moveToCurrentRow();
        row.beforeFirst();
        return row;
    }

    private static void column(RowSetMetaDataImpl metadata, int index, String name, int type) throws SQLException {
        metadata.setColumnName(index, name);
        metadata.setColumnLabel(index, name);
        metadata.setColumnType(index, type);
    }
}
