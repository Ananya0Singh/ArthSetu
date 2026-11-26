
package com.loan.nexora.entity;

import java.util.Locale;
import java.util.Optional;

public enum SchemeType {

    MICRO_FINANCE,
    TERM_LOAN,
    EDUCATION_LOAN,
    BUSINESS_LOAN,
    AGRICULTURE_LOAN,
    STREET_VENDOR_LOAN,
    SOCIAL_WELFARE_LOAN,
    ARTISAN_LOAN,
    DAIRY_ANIMAL_HUSBANDRY_LOAN,
    HOUSING_LOAN;

    public static Optional<SchemeType> fromCategory(String category) {

        if (category == null) {
            return Optional.empty();
        }

        return switch (category.trim().toUpperCase(Locale.ROOT)) {

            case "EDUCATION", "EDUCATION_LOAN" ->
                    Optional.of(EDUCATION_LOAN);

            case "MICRO_FINANCE" ->
                    Optional.of(MICRO_FINANCE);

            case "TERM_LOAN" ->
                    Optional.of(TERM_LOAN);

            case "BUSINESS_LOAN" ->
                    Optional.of(BUSINESS_LOAN);

            case "AGRICULTURE_LOAN" ->
                    Optional.of(AGRICULTURE_LOAN);

            case "STREET_VENDOR_LOAN" ->
                    Optional.of(STREET_VENDOR_LOAN);

            case "SOCIAL_WELFARE_LOAN" ->
                    Optional.of(SOCIAL_WELFARE_LOAN);

            case "ARTISAN_LOAN" ->
                    Optional.of(ARTISAN_LOAN);

            case "DAIRY_ANIMAL_HUSBANDRY_LOAN" ->
                    Optional.of(DAIRY_ANIMAL_HUSBANDRY_LOAN);

            case "HOUSING_LOAN" ->
                    Optional.of(HOUSING_LOAN);

            default -> Optional.empty();
        };
    }

    public boolean matchesCategory(String category) {
        return fromCategory(category)
                .map(type -> type == this)
                .orElse(false);
    }
}
