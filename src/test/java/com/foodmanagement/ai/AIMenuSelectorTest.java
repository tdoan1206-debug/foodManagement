package com.foodmanagement.ai;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AIMenuSelectorTest {
    @Test
    void capsCandidatesDeterministicallyAndGivesCategoriesRoundRobinCoverage() {
        List<AIMenuContext.Item> menu = new ArrayList<>();
        for (int i = 1; i <= 80; i++) {
            String category = switch (i % 4) { case 0 -> "Đồ uống"; case 1 -> "Món chính"; case 2 -> "Tráng miệng"; default -> "Món ăn kèm"; };
            menu.add(new AIMenuContext.Item(i, "Món " + i, category, null,
                    new BigDecimal("1000.00"), null, null, new BigDecimal("1000.00")));
        }
        List<AIMenuContext.Item> selected = AIMenuSelector.select(menu, "combo cho 2 người", new BigDecimal("5000"));

        assertEquals(30, selected.size());
        assertEquals(selected, AIMenuSelector.select(menu, "combo cho 2 người", new BigDecimal("5000")));
        assertEquals(4, selected.stream().map(AIMenuContext.Item::category).distinct().count());
    }
}
