package com.foodmanagement.model;

/** Table states and the independent count of OPEN orders. */
public record DashboardOperations(long availableTables, long occupiedTables, long inactiveTables,
                                  long openOrders, long inactiveTablesWithOpenOrders) { }
