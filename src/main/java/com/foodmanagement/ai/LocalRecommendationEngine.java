package com.foodmanagement.ai;

import com.foodmanagement.model.OrderSummary;
import com.foodmanagement.service.OrderPricingService;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Bounded, deterministic recommendations from the current, service-validated sales menu. */
final class LocalRecommendationEngine {
    static final int MAX_CANDIDATES = 30;
    static final int MAX_OPTIONS = 3;
    private static final int MAX_GUESTS = 8;
    private static final int MAX_ANCHORS = 30;
    private static final int MAX_VARIANTS_PER_ANCHOR = 3;
    private static final int MAX_INTERMEDIATE_PLANS = MAX_ANCHORS * MAX_VARIANTS_PER_ANCHOR;
    private static final Pattern GUEST_COUNT = Pattern.compile(
            "(?<![\\p{L}\\p{N}])([+-]?[0-9]+(?:[.,][0-9]+)*)\\s*(nguoi|khach|suat|phan an)(?![\\p{L}])");
    private static final Set<String> STOP_WORDS = Set.of("goi", "y", "mon", "cho", "toi", "minh", "co",
            "nao", "giup", "hay", "va", "voi", "duoi", "khong", "qua", "nguoi", "khach", "combo",
            "tiep", "tuc", "khac", "them", "mot", "phan", "suat", "ngan", "sach", "tiet", "kiem",
            "dang", "khuyen", "mai", "khuyenmai", "re", "gia", "muc", "da", "an", "chinh", "nhe",
            "vai", "bat", "ky");

    private final OrderPricingService pricing;

    LocalRecommendationEngine(OrderPricingService pricing) {
        this.pricing = pricing;
    }

    JsonObject recommend(String query, List<AIMenuData.Entry> menu, BigDecimal budget,
                         List<AIConversationMessage> history, LocalDateTime now) {
        if (menu != null && menu.size() > MAX_CANDIDATES) {
            throw new IllegalArgumentException("Local recommendations require a bounded candidate menu.");
        }
        Analysis analysis = analyze(query, history, menu, budget != null);
        if (analysis.dietarySafetyConcern()) {
            return response("clarification", "Thực đơn chưa có thông tin thành phần hoặc dị ứng đã xác minh. "
                    + "Vui lòng kiểm tra với nhân viên hoặc nhà bếp.", List.of());
        }
        if (analysis.guestCountUnsupported()) {
            return response("clarification", "Hiện hệ thống hỗ trợ gợi ý combo cho tối đa 8 khách. "
                    + "Vui lòng chia nhỏ số khách để tiếp tục.", List.of());
        }
        if (analysis.guestCountAmbiguous()) {
            return response("clarification", "Bạn muốn gợi ý cho bao nhiêu khách? Hãy ghi rõ số người.", List.of());
        }
        if (menu == null || menu.isEmpty()) {
            return response("no_match", "Hiện chưa có món hợp lệ trong thực đơn để gợi ý.", List.of());
        }
        List<AIMenuData.Entry> candidates = menu.stream().filter(LocalRecommendationEngine::validEntry)
                .filter(entry -> !analysis.promotionOnly() || entry.promotion() != null)
                .filter(entry -> analysis.specificFoodIds().isEmpty() || analysis.specificFoodIds().contains(entry.food().id()))
                .filter(entry -> !analysis.excludePreviousFoods() || !analysis.previousFoodIds().contains(entry.food().id()))
                .sorted(candidateOrder(analysis, now)).toList();
        if (analysis.namedItemNotFound()) {
            return response("no_match", "Không tìm thấy món bạn nêu trong thực đơn hiện tại.", List.of());
        }
        if (candidates.isEmpty()) {
            return response("no_match", analysis.promotionOnly()
                    ? "Chưa có món đang khuyến mại phù hợp trong thực đơn hiện tại."
                    : "Chưa tìm thấy món khớp với yêu cầu trong thực đơn hiện tại.", List.of());
        }

        List<FoodGroup> required = new ArrayList<>(analysis.groups());
        boolean combo = analysis.combo() || analysis.guests() > 1;
        if (required.isEmpty() && combo) required.addAll(List.of(FoodGroup.MAIN, FoodGroup.DRINK));
        List<AIMenuData.Entry> anchors;
        FoodGroup anchorGroup = required.isEmpty() ? null : required.getFirst();
        if (!analysis.specificFoodIds().isEmpty()) {
            anchors = candidates.stream().filter(entry -> analysis.specificFoodIds().contains(entry.food().id()))
                    .filter(entry -> anchorGroup == null || group(entry) == anchorGroup).toList();
        } else if (anchorGroup == null) anchors = candidates;
        else anchors = candidates.stream().filter(entry -> group(entry) == anchorGroup).toList();
        if (anchors.isEmpty()) {
            return response("no_match", "Thực đơn hiện tại chưa có món thuộc đủ nhóm bạn yêu cầu.", List.of());
        }

        List<Plan> plans = new ArrayList<>(MAX_INTERMEDIATE_PLANS);
        Set<String> seen = new HashSet<>();
        for (AIMenuData.Entry anchor : anchors.stream().limit(MAX_ANCHORS).toList()) {
            for (int variant = 0; variant < MAX_VARIANTS_PER_ANCHOR; variant++) {
                Plan plan = createPlan(anchor, anchorGroup, required, candidates, analysis, budget, now, variant);
                if (plan == null) continue;
                String signature = plan.signature();
                if (seen.add(signature)) plans.add(plan);
                if (plans.size() == MAX_INTERMEDIATE_PLANS) break;
            }
            if (plans.size() == MAX_INTERMEDIATE_PLANS) break;
        }
        if (plans.isEmpty()) {
            String message = budget == null
                    ? "Chưa có phương án đáp ứng đủ nhóm món trong thực đơn hiện tại."
                    : "Chưa có phương án trong thực đơn đáp ứng đủ yêu cầu và ngân sách. Hãy thử tăng ngân sách hoặc nới nhóm món.";
            return response("no_match", message, List.of());
        }

        plans.sort(Comparator.comparingInt(Plan::relevance).reversed()
                .thenComparing(Plan::hasPromotion, Comparator.reverseOrder())
                .thenComparing(Plan::total)
                .thenComparing(Plan::signature));
        List<Plan> selected = plans.stream().limit(MAX_OPTIONS).toList();
        JsonArray options = new JsonArray();
        for (int i = 0; i < selected.size(); i++) {
            Plan plan = selected.get(i);
            JsonObject option = new JsonObject();
            option.addProperty("title", combo ? "Phương án thực đơn " + (i + 1) : "Gợi ý từ thực đơn " + (i + 1));
            option.addProperty("reason", reason(plan, required, analysis));
            JsonArray items = new JsonArray();
            plan.quantities().forEach((entry, quantity) -> {
                JsonObject item = new JsonObject();
                item.addProperty("foodId", entry.food().id());
                item.addProperty("quantity", quantity);
                items.add(item);
            });
            option.add("items", items);
            options.add(option);
        }
        return response("recommendations", "Các món được chọn từ thực đơn hiện tại; giá và khuyến mại sẽ được ứng dụng xác minh.", options);
    }

    static boolean isDietarySafetyConcern(String text) {
        String value = fold(text);
        boolean plantBased = Pattern.compile("(?iu)(?<![\\p{L}\\p{N}])chay(?![\\p{L}\\p{N}])")
                .matcher(text == null ? "" : text).find();
        return plantBased || containsAny(value, "di ung", "allerg", "vegan", "halal", "gluten",
                "lactose", "khong duong", "it duong", "khong cay", "it cay", "khong chua", "khong an");
    }

    static boolean isContinuation(String text) {
        String value = fold(text);
        return containsAny(value, "tiep tuc", "tiep di", "mon khac", "cai khac", "lua chon khac", "them nua",
                "con mon", "con lua chon", "doi mon", "another", "more options", "continue");
    }

    static String contextualQuery(String current, List<AIConversationMessage> history) {
        if (!isContinuation(current) || history == null) return current;
        for (int i = history.size() - 1; i >= 0; i--) {
            AIConversationMessage message = history.get(i);
            if (message.role() == AIConversationMessage.Role.USER) {
                return message.content() + " " + current;
            }
        }
        return current;
    }

    static Set<Long> previousFoodIds(List<AIConversationMessage> history) {
        if (history == null || history.isEmpty()) return Set.of();
        Set<Long> ids = new LinkedHashSet<>();
        Pattern idPattern = Pattern.compile("\\\"foodId\\\"\\s*:\\s*([0-9]+)");
        for (AIConversationMessage message : history) {
            if (message.role() != AIConversationMessage.Role.ASSISTANT) continue;
            Matcher matcher = idPattern.matcher(message.content());
            while (matcher.find()) {
                try { ids.add(Long.parseLong(matcher.group(1))); }
                catch (NumberFormatException ignored) { }
            }
        }
        return Set.copyOf(ids);
    }

    private Plan createPlan(AIMenuData.Entry anchor, FoodGroup anchorGroup, List<FoodGroup> required,
                            List<AIMenuData.Entry> candidates, Analysis analysis, BigDecimal budget,
                            LocalDateTime now, int variant) {
        LinkedHashMap<AIMenuData.Entry, Integer> quantities = new LinkedHashMap<>();
        quantities.put(anchor, analysis.guests());
        BigDecimal runningTotal = lineTotal(anchor, analysis.guests(), now);
        if (budget != null && runningTotal.compareTo(budget) > 0) return null;
        for (FoodGroup needed : required) {
            if (quantities.keySet().stream().anyMatch(entry -> group(entry) == needed)) continue;
            BigDecimal currentTotal = runningTotal;
            List<AIMenuData.Entry> eligible = candidates.stream()
                    .filter(entry -> group(entry) == needed)
                    .filter(entry -> !quantities.containsKey(entry))
                    .filter(entry -> budget == null || currentTotal.add(lineTotal(entry, analysis.guests(), now)).compareTo(budget) <= 0)
                    .sorted(candidateOrder(analysis, now)).toList();
            if (eligible.isEmpty()) return null;
            AIMenuData.Entry companion = eligible.get(variant % eligible.size());
            quantities.put(companion, analysis.guests());
            runningTotal = runningTotal.add(lineTotal(companion, analysis.guests(), now));
            if (runningTotal.compareTo(OrderSummary.MAX_INVOICE_SUBTOTAL) > 0) return null;
        }
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        boolean promotion = false;
        int relevance = 0;
        for (Map.Entry<AIMenuData.Entry, Integer> row : quantities.entrySet()) {
            total = total.add(lineTotal(row.getKey(), row.getValue(), now)).setScale(2);
            promotion |= row.getKey().promotion() != null;
            relevance += relevance(row.getKey(), analysis.queryTerms());
        }
        if (total.compareTo(OrderSummary.MAX_INVOICE_SUBTOTAL) > 0
                || (budget != null && total.compareTo(budget) > 0)) return null;
        return new Plan(quantities, total, promotion, relevance);
    }

    private BigDecimal lineTotal(AIMenuData.Entry entry, int quantity, LocalDateTime now) {
        Long promotionId = entry.promotion() == null ? null : entry.promotion().id();
        return pricing.estimate(entry.food().price(), quantity, promotionId, entry.promotion(), now).totalAmount();
    }

    private static Comparator<AIMenuData.Entry> candidateOrder(Analysis analysis, LocalDateTime now) {
        Comparator<AIMenuData.Entry> byPrice = Comparator.comparing(row -> row.promptItem().estimatedUnitPrice());
        Comparator<AIMenuData.Entry> byRelevance = Comparator.comparingInt(
                (AIMenuData.Entry row) -> relevance(row, analysis.queryTerms())).reversed();
        Comparator<AIMenuData.Entry> order = analysis.savings() || analysis.budgetSpecified()
                ? byPrice.thenComparing(byRelevance)
                : byRelevance.thenComparing(byPrice);
        return order.thenComparing((AIMenuData.Entry row) -> row.promotion() != null, Comparator.reverseOrder())
                .thenComparingLong(row -> row.food().id());
    }

    private static int relevance(AIMenuData.Entry entry, Set<String> terms) {
        Set<String> fields = terms(entry.food().name() + " " + entry.category().name() + " "
                + (entry.food().description() == null ? "" : entry.food().description()));
        int score = 0;
        for (String term : terms) if (fields.contains(term)) score += 10;
        return score;
    }

    private static String reason(Plan plan, List<FoodGroup> required, Analysis analysis) {
        if (!required.isEmpty()) return "Đáp ứng các nhóm món được yêu cầu từ thực đơn hiện tại";
        if (analysis.promotionOnly()) return "Món có khuyến mại đang hiệu lực";
        if (!analysis.specificFoodIds().isEmpty()) return "Khớp với tên món bạn đã nêu";
        return "Được chọn từ các món đang bán trong thực đơn";
    }

    private static FoodGroup group(AIMenuData.Entry entry) {
        String category = fold(entry.category().name());
        if (containsAny(category, "do uong", "thuc uong", "nuoc uong", "beverage", "drink")) return FoodGroup.DRINK;
        if (containsAny(category, "trang mieng", "dessert", "mon ngot")) return FoodGroup.DESSERT;
        if (containsAny(category, "an kem", "khai vi", "an vat", "snack", "side")) return FoodGroup.SNACK;
        if (containsAny(category, "mon chinh", "do an", "thuc an", "main")) return FoodGroup.MAIN;
        return FoodGroup.UNKNOWN;
    }

    private static boolean validEntry(AIMenuData.Entry entry) {
        return entry != null && entry.food() != null && entry.category() != null
                && entry.food().id() > 0 && entry.category().id() > 0 && entry.category().active()
                && entry.food().available() && entry.food().name() != null && !entry.food().name().isBlank()
                && entry.food().price() != null && entry.food().price().signum() >= 0
                && entry.food().price().scale() <= 2 && entry.food().price().precision() <= 12;
    }

    private static Analysis analyze(String current, List<AIConversationMessage> history, List<AIMenuData.Entry> menu,
                                    boolean budgetSpecified) {
        String query = contextualQuery(current, history);
        String folded = fold(query);
        Set<FoodGroup> groups = new LinkedHashSet<>();
        if (containsAny(folded, "mon chinh", "do an", "thuc an", "main dish")) groups.add(FoodGroup.MAIN);
        if (containsAny(folded, "do uong", "thuc uong", "nuoc uong", "drink", "beverage")) groups.add(FoodGroup.DRINK);
        if (containsAny(folded, "mon nhe", "an nhe", "an vat", "khai vi", "snack", "mon an kem")) groups.add(FoodGroup.SNACK);
        if (containsAny(folded, "trang mieng", "mon ngot", "dessert")) groups.add(FoodGroup.DESSERT);
        Matcher guestsMatcher = GUEST_COUNT.matcher(foldGuestCount(query));
        int guests = 1;
        int rawGuests = 1;
        boolean guestCountUnsupported = false;
        boolean guestCountAmbiguous = false;
        boolean hasGuestCount = guestsMatcher.find();
        if (hasGuestCount) {
            try {
                if (guestsMatcher.group(1).startsWith("+")) throw new NumberFormatException();
                rawGuests = Integer.parseInt(guestsMatcher.group(1));
                guestCountUnsupported = rawGuests < 1 || rawGuests > MAX_GUESTS;
            } catch (NumberFormatException ignored) {
                guestCountUnsupported = true;
            }
            guests = Math.max(1, Math.min(MAX_GUESTS, rawGuests));
            if (guestsMatcher.find()) guestCountAmbiguous = true;
        } else {
            guestCountAmbiguous = containsAny(folded, "nhieu nguoi", "nhieu khach", "vai nguoi", "ca nha");
        }
        Set<String> queryTerms = terms(folded);
        boolean combo = containsAny(folded, "combo", "bua an", "bua trua", "bua toi", "set an");
        boolean promotionOnly = containsAny(folded, "khuyen mai", "khuyen mai dang", "uu dai", "dang giam gia");
        boolean savings = containsAny(folded, "tiet kiem", "gia re", "re nhat", "tiet kiem chi phi");
        boolean exclude = containsAny(folded, "khac", "doi mon", "another", "different", "more options");
        Set<Long> previous = exclude ? previousFoodIds(history) : Set.of();
        Set<Long> specific = new LinkedHashSet<>();
        String normalizedQuery = " " + fold(query) + " ";
        for (AIMenuData.Entry entry : menu == null ? List.<AIMenuData.Entry>of() : menu) {
            if (entry != null && entry.food() != null && entry.food().name() != null) {
                String normalizedName = fold(entry.food().name());
                if (normalizedName.codePointCount(0, normalizedName.length()) >= 3
                        && normalizedQuery.contains(" " + normalizedName + " ")) {
                    specific.add(entry.food().id());
                }
            }
        }
        String afterMon = folded.contains(" mon ")
                ? folded.substring(folded.indexOf(" mon ") + 5).trim() : "";
        boolean namedItemNotFound = specific.isEmpty() && groups.isEmpty() && !afterMon.isEmpty()
                && terms(afterMon).stream().anyMatch(term -> !STOP_WORDS.contains(term)
                        && term.codePoints().anyMatch(Character::isLetter));
        return new Analysis(query, Set.copyOf(groups), guests, combo, promotionOnly, savings,
                isDietarySafetyConcern(current), exclude, previous, specific, queryTerms, budgetSpecified,
                guestCountUnsupported, guestCountAmbiguous, namedItemNotFound);
    }

    private static Set<String> terms(String value) {
        Set<String> result = new HashSet<>();
        for (String term : value.split("[^\\p{L}\\p{N}]+")) {
            if (term.codePointCount(0, term.length()) > 1 && !STOP_WORDS.contains(term)) result.add(term);
        }
        return result;
    }

    private static String fold(String value) {
        String normalized = Normalizer.normalize(value == null ? "" : value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").replace('đ', 'd').replace('Đ', 'd').toLowerCase(Locale.ROOT);
        return normalized.replaceAll("[^\\p{L}\\p{N}]+", " ").trim().replaceAll("\\s+", " ");
    }

    private static String foldGuestCount(String value) {
        String normalized = Normalizer.normalize(value == null ? "" : value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").replace('đ', 'd').replace('Đ', 'd').toLowerCase(Locale.ROOT);
        return normalized.replaceAll("[^\\p{L}\\p{N}+.,-]+", " ").trim().replaceAll("\\s+", " ");
    }

    private static boolean containsAny(String value, String... phrases) {
        for (String phrase : phrases) {
            if (value.contains(fold(phrase))) return true;
        }
        return false;
    }

    private static JsonObject response(String kind, String message, List<?> ignored) {
        return response(kind, message, new JsonArray());
    }

    private static JsonObject response(String kind, String message, JsonArray options) {
        JsonObject result = new JsonObject();
        result.addProperty("kind", kind);
        result.addProperty("message", message);
        result.add("recommendations", options);
        return result;
    }

    private enum FoodGroup { MAIN, DRINK, SNACK, DESSERT, UNKNOWN }
    private record Analysis(String query, Set<FoodGroup> groups, int guests, boolean combo, boolean promotionOnly,
                            boolean savings, boolean dietarySafetyConcern, boolean excludePreviousFoods,
                            Set<Long> previousFoodIds, Set<Long> specificFoodIds, Set<String> queryTerms,
                            boolean budgetSpecified, boolean guestCountUnsupported, boolean guestCountAmbiguous,
                            boolean namedItemNotFound) { }
    private record Plan(Map<AIMenuData.Entry, Integer> quantities, BigDecimal total, boolean hasPromotion, int relevance) {
        Plan {
            quantities = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(quantities));
        }
        String signature() {
            return quantities.entrySet().stream().sorted(Comparator.comparingLong(row -> row.getKey().food().id()))
                    .map(row -> row.getKey().food().id() + ":" + row.getValue()).reduce((a, b) -> a + "," + b).orElse("");
        }
    }
}
