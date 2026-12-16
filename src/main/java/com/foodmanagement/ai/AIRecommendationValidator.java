package com.foodmanagement.ai;

import com.foodmanagement.ai.AIRecommendationResult.Failure;
import com.foodmanagement.ai.AIRecommendationResult.Source;
import com.foodmanagement.ai.AIRecommendationResult.Status;
import com.foodmanagement.model.OrderSummary;
import com.foodmanagement.service.BusinessException;
import com.foodmanagement.service.OrderPricingService;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Strictly validates model output and builds all food and money fields from a fresh Java menu read. */
final class AIRecommendationValidator {
    private static final int MAX_OPTIONS = 3;
    private static final int MAX_ITEMS_PER_OPTION = 8;
    private static final int MAX_QUANTITY = 1000;
    private static final Pattern CURRENCY = Pattern.compile(
            "(?iu)(?:\\d[\\d., ]*\\s*(?:đồng|đ|vnđ|vnd|₫|nghìn|ngàn|k\\b|%)|(?:đ|vnđ|vnd|₫)\\s*\\d)");
    private static final Pattern NUMERIC_CLAIM = Pattern.compile("[0-9]");

    private final OrderPricingService pricing;

    AIRecommendationValidator(OrderPricingService pricing) {
        this.pricing = pricing;
    }

    Validation validate(JsonObject output, List<AIMenuData.Entry> sentMenu,
                         List<AIMenuData.Entry> currentMenu, BigDecimal budget,
                         LocalDateTime referenceTime) {
        return validate(output, sentMenu, currentMenu, budget, referenceTime, Source.GEMINI);
    }

    Validation validate(JsonObject output, List<AIMenuData.Entry> sentMenu,
                         List<AIMenuData.Entry> currentMenu, BigDecimal budget,
                         LocalDateTime referenceTime, Source source) {
        try {
            requireKeys(output, Set.of("kind", "message", "recommendations"));
            String kind = string(output.get("kind"), 30);
            String message = string(output.get("message"), 600);
            JsonArray rows = array(output.get("recommendations"));
            if (rows.size() > MAX_OPTIONS) throw invalid();
            if (!Set.of("answer", "recommendations", "no_match", "clarification").contains(kind)) throw invalid();
            if (!kind.equals("recommendations")) {
                if (!rows.isEmpty()) throw invalid();
                return switch (kind) {
                    case "answer" -> new Validation(result(Status.ANSWER, safeAnswer(message), List.of(), List.of(), null, source), false);
                    case "no_match" -> new Validation(result(Status.NO_MATCH,
                            safeAnswer(message), List.of(), List.of(), null, source), false);
                    default -> new Validation(result(Status.CLARIFICATION_REQUIRED, safeAnswer(message), List.of(), List.of(), null, source), false);
                };
            }
            if (rows.isEmpty()) throw invalid();
            Map<Long, AIMenuData.Entry> sent = byId(sentMenu);
            Map<Long, AIMenuData.Entry> fresh = byId(currentMenu);
            List<AIRecommendationOption> valid = new ArrayList<>();
            List<String> warnings = new ArrayList<>();
            for (JsonElement row : rows) {
                try {
                    AIRecommendationOption option = option(object(row), sent, fresh, budget, referenceTime);
                    valid.add(option);
                } catch (RuntimeException invalidOption) {
                    warnings.add("Một phương án bị loại vì dữ liệu không hợp lệ hoặc món không còn khả dụng.");
                }
            }
            if (valid.isEmpty()) {
                return new Validation(result(Status.SERVICE_ERROR, "Không thể xác minh các phương án AI trả về.",
                        List.of(), warnings, Failure.VALIDATION_FAILED, source), true);
            }
            return new Validation(result(Status.RECOMMENDATIONS,
                    "Dưới đây là các lựa chọn từ thực đơn hiện tại. Giá và khuyến mại đã được ứng dụng tính lại.",
                    valid, warnings, null, source), true);
        } catch (RuntimeException invalid) {
            return new Validation(result(Status.SERVICE_ERROR, "Phản hồi AI không đúng định dạng sử dụng được.",
                    List.of(), List.of(), Failure.INVALID_RESPONSE, source), false);
        }
    }

    private AIRecommendationOption option(JsonObject row, Map<Long, AIMenuData.Entry> sent,
                                          Map<Long, AIMenuData.Entry> fresh, BigDecimal budget,
                                          LocalDateTime referenceTime) {
        requireKeys(row, Set.of("title", "reason", "items"));
        String title = string(row.get("title"), 100);
        String reason = string(row.get("reason"), 300);
        if (CURRENCY.matcher(title).find() || CURRENCY.matcher(reason).find()) throw invalid();
        JsonArray requested = array(row.get("items"));
        if (requested.isEmpty() || requested.size() > MAX_ITEMS_PER_OPTION) throw invalid();
        Map<Long, Integer> merged = new LinkedHashMap<>();
        for (JsonElement element : requested) {
            JsonObject item = object(element);
            requireKeys(item, Set.of("foodId", "quantity"));
            long id = integer(item.get("foodId"), Long.MAX_VALUE);
            int quantity = (int) integer(item.get("quantity"), MAX_QUANTITY);
            if (id < 1 || quantity < 1 || !sent.containsKey(id) || !fresh.containsKey(id)) throw invalid();
            int totalQuantity = Math.addExact(merged.getOrDefault(id, 0), quantity);
            if (totalQuantity > MAX_QUANTITY) throw invalid();
            merged.put(id, totalQuantity);
        }
        List<AIRecommendedItem> items = new ArrayList<>();
        BigDecimal subtotal = zero(), discountTotal = zero(), total = zero();
        for (Map.Entry<Long, Integer> item : merged.entrySet()) {
            AIMenuData.Entry current = fresh.get(item.getKey());
            Long linkedPromotionId = current.promotion() == null ? null : current.promotion().id();
            OrderPricingService.PriceEstimate price = pricing.estimate(current.food().price(), item.getValue(),
                    linkedPromotionId, current.promotion(), referenceTime);
            OrderPricingService.PriceEstimate unitPrice = pricing.estimate(current.food().price(), 1,
                    linkedPromotionId, current.promotion(), referenceTime);
            subtotal = addWithinLimit(subtotal, price.grossAmount());
            discountTotal = addWithinLimit(discountTotal, price.discountAmount());
            total = addWithinLimit(total, price.totalAmount());
            items.add(new AIRecommendedItem(current.food().id(), current.food().name(), current.category().name(),
                    item.getValue(), current.food().price().setScale(2), unitPrice.discountAmount(),
                    unitPrice.totalAmount(),
                    price.grossAmount(), price.discountAmount(), price.totalAmount(),
                    price.promotion() == null ? null : price.promotion().name(),
                    price.promotion() == null ? null : price.promotion().discountPercent()));
        }
        if (total.compareTo(OrderSummary.MAX_INVOICE_SUBTOTAL) > 0
                || (budget != null && total.compareTo(budget) > 0)) throw invalid();
        return new AIRecommendationOption(title, reason, items, subtotal, discountTotal, total);
    }

    private static Map<Long, AIMenuData.Entry> byId(List<AIMenuData.Entry> entries) {
        Map<Long, AIMenuData.Entry> result = new LinkedHashMap<>();
        for (AIMenuData.Entry entry : entries) result.put(entry.food().id(), entry);
        return result;
    }

    private static void requireKeys(JsonObject object, Set<String> required) {
        if (object == null || !object.keySet().equals(required)) throw invalid();
        for (String key : required) if (object.get(key) == null || object.get(key).isJsonNull()) throw invalid();
    }

    private static String string(JsonElement element, int maxCodePoints) {
        if (!(element instanceof JsonPrimitive primitive) || !primitive.isString()) throw invalid();
        String value = primitive.getAsString().strip();
        int length = value.codePointCount(0, value.length());
        if (length == 0 || length > maxCodePoints) throw invalid();
        return value;
    }

    private static String safeAnswer(String message) {
        if (CURRENCY.matcher(message).find() || NUMERIC_CLAIM.matcher(message).find()) {
            return "Thông tin giá và khuyến mại sẽ lấy từ dữ liệu thực đơn đã được ứng dụng xác minh.";
        }
        return message;
    }

    private static long integer(JsonElement element, long max) {
        if (!(element instanceof JsonPrimitive primitive) || !primitive.isNumber()
                || !primitive.getAsString().matches("[0-9]+")) throw invalid();
        try {
            long value = primitive.getAsBigDecimal().longValueExact();
            if (value > max) throw invalid();
            return value;
        } catch (ArithmeticException exception) {
            throw invalid();
        }
    }

    private static JsonArray array(JsonElement element) {
        if (element == null || !element.isJsonArray()) throw invalid();
        return element.getAsJsonArray();
    }

    private static JsonObject object(JsonElement element) {
        if (element == null || !element.isJsonObject()) throw invalid();
        return element.getAsJsonObject();
    }

    private static BigDecimal addWithinLimit(BigDecimal left, BigDecimal right) {
        BigDecimal total = left.add(right).setScale(2);
        if (total.compareTo(OrderSummary.MAX_INVOICE_SUBTOTAL) > 0) throw invalid();
        return total;
    }

    private static BigDecimal zero() { return BigDecimal.ZERO.setScale(2); }
    private static IllegalArgumentException invalid() { return new IllegalArgumentException("Invalid AI output."); }

    private static AIRecommendationResult result(Status status, String message, List<AIRecommendationOption> options,
                                                 List<String> warnings, Failure failure) {
        return result(status, message, options, warnings, failure, Source.GEMINI);
    }

    private static AIRecommendationResult result(Status status, String message, List<AIRecommendationOption> options,
                                                 List<String> warnings, Failure failure, Source source) {
        return new AIRecommendationResult(status, source, message, options, warnings, failure);
    }

    record Validation(AIRecommendationResult result, boolean needsFreshMenu) { }
}
