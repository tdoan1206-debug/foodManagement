package com.foodmanagement.dao;

import com.foodmanagement.model.DashboardOperations;
import java.sql.SQLException;

public interface DashboardRepository {
    DashboardOperations operations() throws SQLException;
}
