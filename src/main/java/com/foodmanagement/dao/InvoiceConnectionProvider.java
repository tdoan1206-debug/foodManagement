package com.foodmanagement.dao;

import java.sql.Connection;
import java.sql.SQLException;

/** Package-private seam for exercising real transaction rollback behavior in integration tests. */
@FunctionalInterface
interface InvoiceConnectionProvider {
    Connection open() throws SQLException;
}
