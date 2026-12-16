package com.foodmanagement.ai;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class AIBudgetParserTest {
    @Test
    void parsesCommonVietnameseCurrencyForms() {
        for (String text : new String[]{"100000", "100.000 đồng", "100.000 VNĐ", "100k", "100 nghìn", "100 ngàn",
                "150 nghin", "100000 vnd", "100.000 dong"}) {
            var result = AIBudgetParser.parse(text);
            assertEquals(AIBudgetParser.State.RESOLVED, result.state(), text);
            BigDecimal expected = text.startsWith("150") ? new BigDecimal("150000.00")
                    : new BigDecimal("100000.00");
            assertEquals(expected, result.amount(), text);
        }
    }

    @Test
    void doesNotTreatPeopleFoodOrIdCountsAsBudget() {
        assertEquals(AIBudgetParser.State.NONE, AIBudgetParser.parse("Gợi ý combo cho 2 người").state());
        assertEquals(AIBudgetParser.State.NONE, AIBudgetParser.parse("Gợi ý món ID 12").state());
        assertEquals(AIBudgetParser.State.RESOLVED,
                AIBudgetParser.parse("Tôi có 100000 cho 2 người").state());
    }

    @Test
    void asksForClarityOnCompetingAmountsAndRejectsOutOfRangeBudgets() {
        assertEquals(AIBudgetParser.State.AMBIGUOUS,
                AIBudgetParser.parse("Ngân sách 100k hay 200k?").state());
        assertEquals(AIBudgetParser.State.AMBIGUOUS,
                AIBudgetParser.parse("Ngân sách khoảng 100").state());
        assertEquals(AIBudgetParser.State.OUT_OF_RANGE,
                AIBudgetParser.parse("Ngân sách 999999999999999 đồng").state());
    }
}
