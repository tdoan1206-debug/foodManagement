package com.foodmanagement.ai;

import com.foodmanagement.model.OrderSummary;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Conservative Vietnamese budget extraction; ambiguous numbers are never guessed. */
final class AIBudgetParser {
    private static final Pattern AMOUNT = Pattern.compile(
            "(?<![\\p{L}\\p{N}])([0-9][0-9., ]*)(?:\\s*(k|nghìn|ngàn|nghin|ngan|dong|đồng|vnđ|vnd))?(?![\\p{L}])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern GROUPED = Pattern.compile("[0-9]{1,3}(?:[.,][0-9]{3})+");
    private static final Pattern QUANTITY_CONTEXT = Pattern.compile(
            "(người|nguoi|món|mon|phần|phan|suất|suat|id|mã|ma|số|so)\\s*$", Pattern.CASE_INSENSITIVE);
    private static final BigDecimal MAX_BUDGET = OrderSummary.MAX_INVOICE_SUBTOTAL;

    private AIBudgetParser() { }

    static Result parse(String text) {
        if (text == null || text.isBlank()) return new Result(State.NONE, null);
        Matcher matcher = AMOUNT.matcher(text);
        List<BigDecimal> certain = new ArrayList<>();
        List<BigDecimal> plausible = new ArrayList<>();
        boolean ambiguousRawAmount = false;
        while (matcher.find()) {
            String raw = matcher.group(1).trim();
            String unit = matcher.group(2);
            String before = text.substring(Math.max(0, matcher.start() - 24), matcher.start());
            String after = text.substring(matcher.end(), Math.min(text.length(), matcher.end() + 16));
            String normalizedBefore = fold(before);
            String normalizedAfter = fold(after);
            if (QUANTITY_CONTEXT.matcher(normalizedBefore).find()
                    || normalizedAfter.matches("(?s)^\\s*(người|nguoi|món|mon|phần|phan|suất|suat|items?)\\b.*")) {
                continue;
            }
            BigDecimal value = toMoney(raw, unit);
            if (value == null) continue;
            if (unit != null) {
                certain.add(value);
            } else {
                boolean budgetCue = normalizedBefore.matches("(?s).*(ngan sach|budget|toi co|minh co|tam|khoang|duoi|toi da|muc).*" );
                int digits = raw.replaceAll("[^0-9]", "").length();
                if (budgetCue || (digits >= 5 && noOtherNumber(text, matcher.start(), matcher.end()))) {
                    if (unit == null && budgetCue && digits < 5) ambiguousRawAmount = true;
                    else plausible.add(value);
                }
            }
        }
        List<BigDecimal> selected = certain.isEmpty() ? plausible : certain;
        if (selected.isEmpty()) return new Result(ambiguousRawAmount ? State.AMBIGUOUS : State.NONE, null);
        if (selected.stream().anyMatch(value -> value.compareTo(MAX_BUDGET) > 0)) {
            return new Result(State.OUT_OF_RANGE, null);
        }
        if (selected.size() != 1) return new Result(State.AMBIGUOUS, null);
        return new Result(State.RESOLVED, selected.getFirst());
    }

    private static boolean noOtherNumber(String text, int start, int end) {
        String copy = text.substring(0, start) + text.substring(end);
        return !Pattern.compile("[0-9]").matcher(copy).find();
    }

    private static BigDecimal toMoney(String raw, String unit) {
        String compact = raw.replace(" ", "");
        if (compact.isEmpty()) return null;
        String digits;
        if (GROUPED.matcher(compact).matches()) {
            digits = compact.replaceAll("[.,]", "");
        } else if (compact.matches("[0-9]+")) {
            digits = compact;
        } else {
            return null;
        }
        try {
            BigDecimal value = new BigDecimal(digits);
            String suffix = unit == null ? "" : fold(unit);
            if (suffix.equals("k")) value = value.multiply(new BigDecimal("1000"));
            if (suffix.equals("nghin") || suffix.equals("ngan")) value = value.multiply(new BigDecimal("1000"));
            return value.setScale(2);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static String fold(String value) {
        return java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").replace('đ', 'd').toLowerCase(Locale.ROOT);
    }

    enum State { NONE, RESOLVED, AMBIGUOUS, OUT_OF_RANGE }
    record Result(State state, BigDecimal amount) { }
}
