package com.loan.nexora.ai;

import com.loan.nexora.dto.QuestionDefinitionResponse;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic, backend-side normaliation of free-text / AI-extracted values
 * into the canonical form QuestionnaireService expects. AI output is untrusted:
 * every value passes through here and then through the existing questionnaire
 * validation before being saved. Returns empty when the value is missing or
 * ambiguous — never guesses.
 */
public final class AnswerNormalizer {

    private AnswerNormalizer() {}

    private static final Pattern NUM_UNIT = Pattern.compile(
            "(\\d+(?:\\.\\d+)?)\\s*(crores?|crs?|cr|lakhs?|lacs?|lakh|lac|l|thousand|hazaar|hazar|k)?(?![a-z])",
            Pattern.CASE_INSENSITIVE);

    /** Normalises a raw value for the given question; empty if it cannot be done unambiguously. */
    public static Optional<String> normalize(QuestionDefinitionResponse q, String raw) {
        if (raw == null || raw.isBlank() || raw.trim().equalsIgnoreCase("null")) return Optional.empty();
        String v = raw.trim();
        switch (q.getQuestionType()) {
            case NUMBER -> {
                return parseAmount(v).filter(a -> a.stripTrailingZeros().scale() <= 0)
                        .map(a -> a.setScale(0, RoundingMode.UNNECESSARY).toPlainString());
            }
            case DECIMAL -> {
                return parseAmount(v).map(a -> a.stripTrailingZeros().toPlainString());
            }
            case BOOLEAN -> {
                return parseBoolean(v);
            }
            case SELECT -> {
                return matchOption(q.getOptions(), v);
            }
            case MULTI_SELECT -> {
                List<String> out = new ArrayList<>();
                for (String part : v.split(",")) {
                    Optional<String> m = matchOption(q.getOptions(), part.trim());
                    if (m.isEmpty()) return Optional.empty();
                    if (!out.contains(m.get())) out.add(m.get());
                }
                return out.isEmpty() ? Optional.empty() : Optional.of(String.join(",", out));
            }
            case DATE -> {
                return v.matches("\\d{4}-\\d{2}-\\d{2}") ? Optional.of(v) : Optional.empty();
            }
            default -> {
                return Optional.of(v.length() > 500 ? v.substring(0, 500) : v);
            }
        }
    }

    /**
     * Parses plain numbers and Indian-style amounts: "6 lakh", "6 lakhs", "₹6 lakh",
     * "8L", "8 lakh rupees", "around 6 lakh", "1.5 crore", "50k", "6,00,000".
     * Several different amounts in one string are ambiguous -> empty.
     */
    public static Optional<BigDecimal> parseAmount(String text) {
        if (text == null) return Optional.empty();
        String t = text.toLowerCase(Locale.ROOT).replace("₹", " ").replace("rs.", " ")
                .replace("rs", " ").replace("inr", " ");
        // strip thousands separators (6,00,000 / 600,000)
        t = t.replaceAll("(?<=\\d),(?=\\d)", "");
        Matcher m = NUM_UNIT.matcher(t);
        BigDecimal found = null;
        while (m.find()) {
            BigDecimal n = new BigDecimal(m.group(1));
            String unit = m.group(2) == null ? "" : m.group(2).toLowerCase(Locale.ROOT);
            BigDecimal mult = switch (unit) {
                case "crore", "crores", "cr", "crs" -> BigDecimal.valueOf(10_000_000L);
                case "lakh", "lakhs", "lac", "lacs", "l" -> BigDecimal.valueOf(100_000L);
                case "thousand", "hazaar", "hazar", "k" -> BigDecimal.valueOf(1_000L);
                default -> BigDecimal.ONE;
            };
            BigDecimal value = n.multiply(mult);
            if (found != null && found.compareTo(value) != 0) return Optional.empty(); // ambiguous
            found = value;
        }
        return Optional.ofNullable(found);
    }

    public static Optional<String> parseBoolean(String v) {
        String t = v.trim().toLowerCase(Locale.ROOT).replaceAll("[.!\\s]+$", "");
        return switch (t) {
            case "true", "yes", "y", "haan", "han", "ha", "haa", "ji haan", "हाँ", "हां", "जी हाँ" -> Optional.of("true");
            case "false", "no", "n", "nahi", "nahin", "na", "nope", "नहीं", "नही" -> Optional.of("false");
            default -> Optional.empty();
        };
    }


    private static Optional<String> matchOption(List<String> options, String v) {

        if (options == null || v == null) {
            return Optional.empty();
        }

        String value = v.trim();

        if (value.isEmpty()) {
            return Optional.empty();
        }

        String key = value.toUpperCase(Locale.ROOT)
                .replaceAll("[\\s-]+", "_");

        for (String o : options) {

            // Skip null options to prevent NullPointerException
            if (o == null) {
                continue;
            }

            String option = o.trim();

            if (option.equalsIgnoreCase(value)
                    || option.toUpperCase(Locale.ROOT)
                    .replaceAll("[\\s-]+", "_")
                    .equals(key)) {

                return Optional.of(o);
            }
        }

        return Optional.empty();
    }

}
