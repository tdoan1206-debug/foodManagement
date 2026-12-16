package com.foodmanagement.ai;

import com.foodmanagement.model.Category;
import com.foodmanagement.model.Food;
import com.foodmanagement.model.Promotion;
import com.foodmanagement.model.SalesMenuItem;
import com.foodmanagement.service.OrderPricingService;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LocalRecommendationEngineTest {
    private static final LocalDateTime NOW = RecommendationFixtures.NOW;
    private final OrderPricingService pricing = new OrderPricingService();
    private final LocalRecommendationEngine engine = new LocalRecommendationEngine(pricing);

    @Test
    void createsDeterministicTwoPersonComboWithinBudgetAndUsesSharedValidatorPricing() {
        Promotion promotion = promotion(9, NOW.minusDays(1), NOW.plusDays(1), true);
        List<AIMenuData.Entry> menu = List.of(
                entry(11, "Món chính", "Cơm gà nướng", "60000.00", promotion),
                entry(12, "Đồ uống", "Trà đào", "20000.00", null),
                entry(13, "Món chính", "Bún bò", "70000.00", null),
                entry(14, "Đồ uống", "Nước ép", "25000.00", null));
        BigDecimal budget = new BigDecimal("160000.00");

        JsonObject first = engine.recommend("Combo cho 2 người dưới 160k", menu, budget, List.of(), NOW);
        JsonObject second = engine.recommend("Combo cho 2 người dưới 160k", menu, budget, List.of(), NOW);
        assertEquals(first, second);
        assertEquals("recommendations", first.get("kind").getAsString());
        var validated = new AIRecommendationValidator(pricing).validate(first, menu, menu, budget, NOW,
                AIRecommendationResult.Source.LOCAL_FALLBACK).result();
        assertEquals(AIRecommendationResult.Status.RECOMMENDATIONS, validated.status());
        assertEquals(AIRecommendationResult.Source.LOCAL_FALLBACK, validated.source());
        var option = validated.recommendations().getFirst();
        assertEquals(new BigDecimal("148000.00"), option.total());
        assertTrue(option.total().compareTo(budget) <= 0);
        assertEquals(2, option.items().size());
        assertTrue(option.items().stream().allMatch(item -> item.quantity() == 2));
        assertTrue(option.items().stream().anyMatch(item -> item.foodId() == 11
                && item.discountAmount().compareTo(BigDecimal.ZERO) > 0));
    }

    @Test
    void matchesNamedMenuItemsAndNeverInventsAnUnknownDish() {
        List<AIMenuData.Entry> menu = List.of(
                entry(11, "Món chính", "Cơm gà nướng", "55000.00", null),
                entry(12, "Đồ uống", "Trà đào", "20000.00", null));
        JsonObject named = engine.recommend("Gợi ý món Cơm gà nướng", menu, null, List.of(), NOW);
        assertEquals("recommendations", named.get("kind").getAsString());
        assertEquals(11, named.getAsJsonArray("recommendations").get(0).getAsJsonObject()
                .getAsJsonArray("items").get(0).getAsJsonObject().get("foodId").getAsLong());
        JsonObject unknown = engine.recommend("Gợi ý món bò wagyu", menu, null, List.of(), NOW);
        assertEquals("no_match", unknown.get("kind").getAsString());
        assertTrue(unknown.get("message").getAsString().contains("Không tìm thấy món"));
    }

    @Test
    void requiresAnActivePromotionWhenUserRequestsPromotionalFood() {
        Promotion active = promotion(9, NOW.minusDays(1), NOW.plusDays(1), true);
        List<AIMenuData.Entry> menu = List.of(
                entry(11, "Món chính", "Cơm gà", "60000.00", active),
                entry(12, "Đồ uống", "Trà", "20000.00", null));
        JsonObject result = engine.recommend("Món nào đang khuyến mại", menu, null, List.of(), NOW);
        assertEquals("recommendations", result.get("kind").getAsString());
        JsonArray items = result.getAsJsonArray("recommendations").get(0).getAsJsonObject().getAsJsonArray("items");
        assertEquals(1, items.size());
        assertEquals(11, items.get(0).getAsJsonObject().get("foodId").getAsLong());
        JsonObject noPromotion = engine.recommend("Món nào đang khuyến mại", List.of(menu.get(1)), null, List.of(), NOW);
        assertEquals("no_match", noPromotion.get("kind").getAsString());
    }

    @Test
    void returnsAtMostThreeDistinctOptionsAndKeepsAStableOrder() {
        List<AIMenuData.Entry> menu = new ArrayList<>();
        for (int i = 1; i <= 8; i++) {
            String group = i % 2 == 0 ? "Đồ uống" : "Món chính";
            menu.add(entry(i, group, "Món lựa chọn " + i, (10000 + i * 1000) + ".00", null));
        }
        JsonObject one = engine.recommend("Combo món chính và đồ uống", menu, null, List.of(), NOW);
        JsonObject two = engine.recommend("Combo món chính và đồ uống", menu, null, List.of(), NOW);
        assertEquals(one.toString(), two.toString());
        JsonArray options = one.getAsJsonArray("recommendations");
        assertTrue(options.size() <= 3);
        List<String> signatures = new ArrayList<>();
        for (var row : options) {
            JsonArray rows = row.getAsJsonObject().getAsJsonArray("items");
            assertEquals(2, rows.size());
            signatures.add(rows.toString());
        }
        assertEquals(signatures.size(), signatures.stream().distinct().count());
    }

    @Test
    void respectsBudgetAndExplainsWhenNoPlanFits() {
        List<AIMenuData.Entry> menu = List.of(
                entry(11, "Món chính", "Cơm gà", "60000.00", null),
                entry(12, "Đồ uống", "Trà", "20000.00", null));
        JsonObject noFit = engine.recommend("Combo cho 2 người dưới 100k", menu,
                new BigDecimal("100000.00"), List.of(), NOW);
        assertEquals("no_match", noFit.get("kind").getAsString());
        assertTrue(noFit.get("message").getAsString().contains("ngân sách"));
        JsonObject noBudget = engine.recommend("Gợi ý món", menu, null, List.of(), NOW);
        assertEquals("recommendations", noBudget.get("kind").getAsString());
    }

    @Test
    void excludesUnavailableFoodAndInactiveCategoryAndRequestsVerifiedDietaryInformation() {
        var active = entry(11, "Món chính", "Cơm", "30000.00", null);
        var stoppedFood = entry(12, "Món chính", "Món đã dừng", "1000.00", null, false, true);
        var stoppedCategory = entry(13, "Món chính", "Món danh mục tắt", "1000.00", null, true, false);
        JsonObject result = engine.recommend("Gợi ý món", List.of(active, stoppedFood, stoppedCategory), null, List.of(), NOW);
        assertEquals("recommendations", result.get("kind").getAsString());
        assertTrue(result.toString().contains("11"));
        assertFalse(result.toString().contains("12"));
        assertFalse(result.toString().contains("13"));
        for (String query : List.of("Món chay", "Mon chay", "món dị ứng đậu phộng", "halal", "không cay")) {
            JsonObject advisory = engine.recommend(query, List.of(active), null, List.of(), NOW);
            assertEquals("clarification", advisory.get("kind").getAsString(), query);
            assertTrue(advisory.get("message").getAsString().contains("nhân viên"));
            assertEquals(0, advisory.getAsJsonArray("recommendations").size());
        }
    }

    @Test
    void capsCandidateMenuAndCarriesSimpleFollowupContext() {
        List<AIMenuData.Entry> oversized = new ArrayList<>();
        for (int i = 1; i <= LocalRecommendationEngine.MAX_CANDIDATES + 1; i++) {
            oversized.add(entry(i, "Món chính", "Món " + i, "10000.00", null));
        }
        assertThrows(IllegalArgumentException.class,
                () -> engine.recommend("Gợi ý món", oversized, null, List.of(), NOW));

        List<AIConversationMessage> history = List.of(
                new AIConversationMessage(AIConversationMessage.Role.USER, "Combo cho 2 người dưới 150k"),
                new AIConversationMessage(AIConversationMessage.Role.ASSISTANT,
                        "Verified menu selections: [{\"items\":[{\"foodId\":11,\"quantity\":2}]}]"));
        assertTrue(LocalRecommendationEngine.contextualQuery("Có món khác?", history)
                .contains("Combo cho 2 người dưới 150k"));
        assertTrue(LocalRecommendationEngine.previousFoodIds(history).contains(11L));
    }

    @Test
    void asksForClarificationAboveSupportedGuestCountAndHonorsExplicitGroups() {
        List<AIMenuData.Entry> menu = List.of(
                entry(11, "Món chính", "Cơm gà", "30000.00", null),
                entry(12, "Đồ uống", "Trà", "10000.00", null),
                entry(13, "Món nhẹ", "Khoai", "8000.00", null));
        JsonObject tooMany = engine.recommend("Combo cho 9 người", menu, null, List.of(), NOW);
        assertEquals("clarification", tooMany.get("kind").getAsString());
        assertEquals("recommendations", engine.recommend("Món chính và đồ uống", menu, null,
                List.of(), NOW).get("kind").getAsString());
        JsonObject unsupported = engine.recommend("Món chính và món tráng miệng", menu, null,
                List.of(), NOW);
        assertEquals("no_match", unsupported.get("kind").getAsString());
    }

    @Test
    void doesNotMisclassifyUnknownCategoriesOrSilentlyChangeGuestCounts() {
        List<AIMenuData.Entry> menu = List.of(
                entry(11, "Món lạ", "Món chưa phân nhóm", "10000.00", null),
                entry(12, "Đồ uống", "Trà", "5000.00", null));
        JsonObject grouped = engine.recommend("Combo món chính và đồ uống", menu, null, List.of(), NOW);
        assertEquals("no_match", grouped.get("kind").getAsString());
        assertTrue(grouped.get("message").getAsString().contains("đủ nhóm"));

        List<AIMenuData.Entry> recognized = List.of(
                entry(21, "Món chính", "Cơm", "10000.00", null),
                entry(22, "Đồ uống", "Trà", "5000.00", null));
        for (int guests : List.of(1, 2, 8)) {
            JsonObject result = engine.recommend("Combo cho " + guests + " người", recognized,
                    null, List.of(), NOW);
            assertEquals("recommendations", result.get("kind").getAsString(), "guests=" + guests);
            JsonArray items = result.getAsJsonArray("recommendations").get(0).getAsJsonObject()
                    .getAsJsonArray("items");
            assertTrue(items.asList().stream().allMatch(item ->
                    item.getAsJsonObject().get("quantity").getAsInt() == guests));
        }
        for (String query : List.of("Combo cho 0 người", "Combo cho -2 người", "Combo cho +2 người",
                "Combo cho 2,5 người", "Combo cho 9 người", "Combo cho 20 người", "Combo cho 100 người",
                "Combo cho nhiều người", "Combo cho 2 người và 3 người")) {
            JsonObject result = engine.recommend(query, recognized, null, List.of(), NOW);
            assertEquals("clarification", result.get("kind").getAsString(), query);
        }
    }

    private static AIMenuData.Entry entry(long id, String categoryName, String name, String price,
                                          Promotion promotion) {
        return entry(id, categoryName, name, price, promotion, true, true);
    }

    private static AIMenuData.Entry entry(long id, String categoryName, String name, String price,
                                          Promotion promotion, boolean foodAvailable, boolean categoryActive) {
        long categoryId = categoryName.equals("Đồ uống") ? 2 : 1;
        Category category = new Category(categoryId, categoryName, null, categoryActive, NOW);
        Food food = RecommendationFixtures.food(id, categoryId, name, null, price, foodAvailable,
                promotion == null ? null : promotion.id());
        BigDecimal amount = new BigDecimal(price);
        var estimate = new OrderPricingService().estimate(amount, 1, promotion == null ? null : promotion.id(), promotion, NOW);
        AIMenuContext.Item prompt = new AIMenuContext.Item(id, name, categoryName, null, amount,
                estimate.promotion() == null ? null : estimate.promotion().name(),
                estimate.promotion() == null ? null : estimate.promotion().discountPercent(), estimate.totalAmount());
        return new AIMenuData.Entry(food, category, promotion, new SalesMenuItem(food, promotion), prompt);
    }

    private static Promotion promotion(long id, LocalDateTime start, LocalDateTime end, boolean active) {
        return new Promotion(id, "Ưu đãi", new BigDecimal("10.00"), start, end, active);
    }
}
