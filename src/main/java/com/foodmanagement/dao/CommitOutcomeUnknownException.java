package com.foodmanagement.dao;

import java.sql.SQLException;

/** The server connection failed while commit was being acknowledged; callers must reload before retry. */
public final class CommitOutcomeUnknownException extends SQLException {
    public CommitOutcomeUnknownException(SQLException cause) {
        super("The database commit outcome could not be confirmed.", cause.getSQLState(), cause.getErrorCode(), cause);
    }
}
