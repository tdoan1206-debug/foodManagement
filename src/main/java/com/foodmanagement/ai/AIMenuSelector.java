package com.foodmanagement.ai;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/** Deterministic relevance ordering with a round-robin category cap. */
final class AIMenuSelector {
    static final int MAX_CANDIDATES = 30;
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Set<String> STOP = Set.of("mon", "an", "cho", "toi", "minh", "goi", "y", "nao", "co",
            "khong", "dang", "nay", "nguoi", "phan", "ngan", "sach", "dong", "vnd", "vn");

    private AIMenuSelector() { }

    static List<AIMenuContext.Item> select(List<AIMenuContext.Item> items, String query,
                                           java.math.BigDecimal budget) {
        if (items.size() <= MAX_CANDIDATES) return List.copyOf(items);
        Set<String> terms = terms(query);
        Map<String, List<Scored>> groups = new LinkedHashMap<>();
        for (AIMenuContext.Item item : items) {
            String category = item.category() == null ? "" : item.category();
            groups.computeIfAbsent(category, ignored -> new ArrayList<>())
                    .add(new Scored(item, score(item, terms, budget)));
        }
        List<List<Scored>> queues = new ArrayList<>();
        groups.entrySet().stream().sorted(Map.Entry.comparingByKey(String.CASE_INSENSITIVE_ORDER))
                .forEach(entry -> queues.add(new ArrayList<>(entry.getValue().stream()
                        .sorted(Comparator.comparingInt(Scored::score).reversed()
                                .thenComparingLong(row -> row.item().foodId())).toList())));
        List<AIMenuContext.Item> chosen = new ArrayList<>(MAX_CANDIDATES);
        while (chosen.size() < MAX_CANDIDATES) {
            boolean added = false;
            List<List<Scored>> round = queues.stream().filter(queue -> !queue.isEmpty())
                    .sorted(Comparator.<List<Scored>>comparingInt(queue -> queue.getFirst().score()).reversed()
                            .thenComparingLong(queue -> queue.getFirst().item().foodId())).toList();
            for (List<Scored> queue : round) {
                if (chosen.size() == MAX_CANDIDATES) break;
                chosen.add(queue.removeFirst().item());
                added = true;
            }
            if (!added) break;
        }
        return List.copyOf(chosen);
    }

    private static int score(AIMenuContext.Item item, Set<String> terms, java.math.BigDecimal budget) {
        Set<String> candidate = terms(item.name() + " " + item.category() + " " + item.description());
        int score = 0;
        for (String term : terms) if (candidate.contains(term)) score += 10;
        if (budget != null) score += item.estimatedUnitPrice().compareTo(budget) <= 0 ? 3 : -3;
        return score;
    }

    private static Set<String> terms(String value) {
        TreeSet<String> result = new TreeSet<>();
        for (String token : fold(value).split("[^\\p{L}\\p{N}]+")) {
            if (token.codePointCount(0, token.length()) >= 2 && !STOP.contains(token)) result.add(token);
        }
        return result;
    }

    private static String fold(String value) {
        return MARKS.matcher(Normalizer.normalize(value == null ? "" : value, Normalizer.Form.NFD))
                .replaceAll("").replace('đ', 'd').toLowerCase(Locale.ROOT);
    }

    private record Scored(AIMenuContext.Item item, int score) { }
}
