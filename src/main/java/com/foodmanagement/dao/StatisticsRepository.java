package com.foodmanagement.dao;

import com.foodmanagement.model.StatisticsGranularity;
import com.foodmanagement.model.StatisticsPeriod;
import com.foodmanagement.model.StatisticsReport;

import java.sql.SQLException;

/** Aggregates a validated period in one consistent read. */
public interface StatisticsRepository {
    StatisticsReport load(StatisticsPeriod period, StatisticsGranularity granularity, int topLimit) throws SQLException;
}
