package com.foodmanagement.model;

import java.math.BigDecimal;

/** Gross sales use stored unit prices and quantities before invoice discounts. */
public record BestSellingFood(long foodId, String snapshotName, long quantity, BigDecimal grossSales) {
}
