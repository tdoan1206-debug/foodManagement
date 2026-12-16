package com.foodmanagement.dao;

import java.sql.SQLException;

/** Revalidates the initiating sales session immediately before an atomic recommendation commit. */
@FunctionalInterface
public interface RecommendationCommitGuard {
    void verify() throws SQLException;
}
