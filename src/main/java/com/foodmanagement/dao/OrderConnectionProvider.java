package com.foodmanagement.dao;

import java.sql.Connection;
import java.sql.SQLException;

/** Package-private connection seam for deterministic transaction failure tests. */
@FunctionalInterface
interface OrderConnectionProvider {
    Connection open() throws SQLException;
}
