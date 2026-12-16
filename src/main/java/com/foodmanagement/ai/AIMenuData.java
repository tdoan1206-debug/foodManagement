package com.foodmanagement.ai;

import com.foodmanagement.model.Category;
import com.foodmanagement.model.Food;
import com.foodmanagement.model.Promotion;
import com.foodmanagement.model.SalesMenuItem;

import java.util.List;

record AIMenuData(AIMenuContext context, List<Entry> entries) {
    AIMenuData {
        entries = List.copyOf(entries);
    }

    record Entry(Food food, Category category, Promotion promotion, SalesMenuItem source,
                 AIMenuContext.Item promptItem) { }
}
