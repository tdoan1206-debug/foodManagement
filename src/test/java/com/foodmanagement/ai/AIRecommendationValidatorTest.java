package com.foodmanagement.ai;

import com.foodmanagement.model.Category;
import com.foodmanagement.model.Food;
import com.foodmanagement.model.Promotion;
import com.foodmanagement.model.SalesMenuItem;
import com.foodmanagement.service.OrderPricingService;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AIRecommendationValidatorTest {
    private static final LocalDateTime NOW = RecommendationFixtures.NOW;
    private static final Category CATEGORY = new Category(1, "Món chính", null, true, NOW);
    private static final Promotion PROMOTION = new Promotion(9, "Giảm 10%", new BigDecimal("10.00"),
            NOW.minusDays(1), NOW.plusDays(1), true);
    private final AIRecommendationValidator validator = new AIRecommendationValidator(new OrderPricingService());
    private final AIMenuData.Entry food = entry(11, "Phở", "50000.00", PROMOTION);
    private final AIMenuData.Entry drink = entry(12, "Trà", "20000.00", null);

    @Test
    void acceptsCandidateAndRecalculatesPromotionAndTotalWithOrderPricingRules() {
        var result = validate(output("recommendations", "Combo", "Phù hợp", "[{\"foodId\":11,\"quantity\":2}]"),
                List.of(food, drink), List.of(food, drink), new BigDecimal("100000.00"));

        assertEquals(AIRecommendationResult.Status.RECOMMENDATIONS, result.result().status());
        var option = result.result().recommendations().getFirst();
        assertEquals(new BigDecimal("100000.00"), option.subtotal());
        assertEquals(new BigDecimal("10000.00"), option.discountAmount());
        assertEquals(new BigDecimal("90000.00"), option.total());
        var item = option.items().getFirst();
        assertEquals(11, item.foodId());
        assertEquals(new BigDecimal("50000.00"), item.unitPrice());
        assertEquals(new BigDecimal("10000.00"), item.discountAmount());
        assertEquals(new BigDecimal("90000.00"), item.estimatedTotal());
    }

    @Test
    void rejectsUnknownIdsAndItemsThatStoppedSellingWhileAiWasPending() {
        var unknown = validate(output("recommendations", "Combo", "Tốt", "[{\"foodId\":999,\"quantity\":1}]"),
                List.of(food), List.of(food), null);
        assertEquals(AIRecommendationResult.Failure.VALIDATION_FAILED, unknown.result().failure());

        var stopped = validate(output("recommendations", "Combo", "Tốt", "[{\"foodId\":11,\"quantity\":1}]"),
                List.of(food), List.of(), null);
        assertEquals(AIRecommendationResult.Failure.VALIDATION_FAILED, stopped.result().failure());
    }

    @Test
    void mergesDuplicatesChecksIntegerQuantityBudgetAndDropsOnlyInvalidOption() {
        String options = "[{\"title\":\"Sai\",\"reason\":\"\",\"items\":[{\"foodId\":11,\"quantity\":1}]},"
                + "{\"title\":\"Đúng\",\"reason\":\"Gọn nhẹ\",\"items\":[{\"foodId\":12,\"quantity\":1},"
                + "{\"foodId\":12,\"quantity\":2}]}]";
        var result = validate(outputRaw("recommendations", "Có lựa chọn", options), List.of(food, drink),
                List.of(food, drink), new BigDecimal("60000.00"));
        assertEquals(AIRecommendationResult.Status.RECOMMENDATIONS, result.result().status());
        assertEquals(1, result.result().recommendations().size());
        assertEquals(3, result.result().recommendations().getFirst().items().getFirst().quantity());
        assertEquals(new BigDecimal("60000.00"), result.result().recommendations().getFirst().total());
        assertEquals(1, result.result().warnings().size());

        var overBudget = validate(output("recommendations", "Combo", "Tốt", "[{\"foodId\":11,\"quantity\":2}]"),
                List.of(food), List.of(food), new BigDecimal("89999.99"));
        assertEquals(AIRecommendationResult.Failure.VALIDATION_FAILED, overBudget.result().failure());
    }

    @Test
    void rejectsDecimalZeroNegativeAndOverflowQuantitiesAndUntrustedPriceText() {
        for (String quantity : new String[]{"1.5", "0", "-1", "1001"}) {
            var result = validate(outputRaw("recommendations", "Combo",
                    "[{\"title\":\"Món\",\"reason\":\"Tốt\",\"items\":[{\"foodId\":12,\"quantity\":"
                            + quantity + "}]}]"), List.of(drink), List.of(drink), null);
            assertEquals(AIRecommendationResult.Failure.VALIDATION_FAILED, result.result().failure(), quantity);
        }
        var fakePrice = validate(output("recommendations", "Combo", "Giá 1.000 đồng", "[{\"foodId\":12,\"quantity\":1}]"),
                List.of(drink), List.of(drink), null);
        assertEquals(AIRecommendationResult.Failure.VALIDATION_FAILED, fakePrice.result().failure());
        assertFalse(fakePrice.result().message().contains("1.000"));
    }

    @Test
    void requiresExactJsonShapeAndDistinguishesAnswersAndNoMatch() {
        JsonObject extra = JsonParser.parseString("{\"kind\":\"answer\",\"message\":\"Có\",\"recommendations\":[],\"sql\":\"DROP\"}").getAsJsonObject();
        assertEquals(AIRecommendationResult.Failure.INVALID_RESPONSE,
                validator.validate(extra, List.of(food), List.of(food), null, NOW).result().failure());
        assertEquals(AIRecommendationResult.Status.ANSWER,
                validate(output("answer", "Có các loại món trong menu.", "", "[]"), List.of(food), List.of(food), null).result().status());
        var priceAnswer = validate(output("answer", "Phở giá 50.000 đồng và giảm 10%.", "", "[]"),
                List.of(food), List.of(food), null).result();
        assertFalse(priceAnswer.message().contains("50.000"));
        assertFalse(priceAnswer.message().contains("10%"));
        assertEquals(AIRecommendationResult.Status.NO_MATCH,
                validate(output("no_match", "Không có.", "", "[]"), List.of(food), List.of(food), null).result().status());
    }

    private AIRecommendationValidator.Validation validate(JsonObject output, List<AIMenuData.Entry> sent,
                                                           List<AIMenuData.Entry> current, BigDecimal budget) {
        return validator.validate(output, sent, current, budget, NOW);
    }

    private static JsonObject output(String kind, String title, String reason, String items) {
        String options = kind.equals("recommendations")
                ? "[{\"title\":\"" + title + "\",\"reason\":\"" + reason + "\",\"items\":" + items + "}]" : "[]";
        return outputRaw(kind, "Phản hồi", options);
    }

    private static JsonObject outputRaw(String kind, String message, String options) {
        return JsonParser.parseString("{\"kind\":\"" + kind + "\",\"message\":\"" + message
                + "\",\"recommendations\":" + options + "}").getAsJsonObject();
    }

    private static AIMenuData.Entry entry(long id, String name, String price, Promotion promotion) {
        Food food = RecommendationFixtures.food(id, 1, name, null, price, true, promotion == null ? null : promotion.id());
        AIMenuContext.Item prompt = new AIMenuContext.Item(id, name, CATEGORY.name(), null,
                new BigDecimal(price), promotion == null ? null : promotion.name(),
                promotion == null ? null : promotion.discountPercent(), new BigDecimal(price));
        SalesMenuItem source = new SalesMenuItem(food, promotion);
        return new AIMenuData.Entry(food, CATEGORY, promotion, source, prompt);
    }
}
