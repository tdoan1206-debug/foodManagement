package com.foodmanagement.model;

/** Menu food with an offer only when its linked promotion is currently usable. */
public record SalesMenuItem(Food food, Promotion promotion) { }
