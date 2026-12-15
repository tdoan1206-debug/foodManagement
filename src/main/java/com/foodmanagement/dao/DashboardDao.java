package com.foodmanagement.dao;

import com.foodmanagement.config.DatabaseConnection;
import com.foodmanagement.model.DashboardOperations;
import java.sql.SQLException;

/** A single read of table states and OPEN orders. */
public final class DashboardDao implements DashboardRepository {
    @Override public DashboardOperations operations() throws SQLException {
        String sql = """
                SELECT COALESCE(SUM(t.is_active = TRUE AND o.table_id IS NULL), 0),
                       COALESCE(SUM(t.is_active = TRUE AND o.table_id IS NOT NULL), 0),
                       COALESCE(SUM(t.is_active = FALSE), 0),
                       (SELECT COUNT(*) FROM orders WHERE status = 'OPEN'),
                       COALESCE(SUM(t.is_active = FALSE AND o.table_id IS NOT NULL), 0)
                FROM restaurant_tables t
                LEFT JOIN (SELECT DISTINCT table_id FROM orders WHERE status = 'OPEN') o ON o.table_id = t.id
                """;
        try (var connection = DatabaseConnection.open()) {
            connection.setReadOnly(true);
            try (var statement = connection.createStatement(); var rows = statement.executeQuery(sql)) {
                rows.next();
                return new DashboardOperations(rows.getLong(1), rows.getLong(2), rows.getLong(3),
                        rows.getLong(4), rows.getLong(5));
            }
        }
    }
}
