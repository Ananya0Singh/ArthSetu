package com.loan.nexora.service;

/**
 * Centralized ArthSetu compatibility-scoring weights (Section 18).
 *
 * These are ArthSetu's own application-level matching weights — they
 * are NOT government-approved scoring criteria. Kept in one place so
 * SchemeRecommendationService never scatters magic numbers.
 *
 * Weights sum to 100. When a criterion doesn't apply to a given scheme
 * (e.g. no income limit configured), SchemeRecommendationService excludes
 * that weight from both the numerator and denominator rather than
 * scoring it as zero.
 */
final class RecommendationWeights {

    static final int INCOME_WEIGHT = 25;
    static final int AMOUNT_WEIGHT = 25;
    static final int PROJECT_TYPE_WEIGHT = 25;
    static final int EDUCATION_WEIGHT = 15;
    static final int FINANCIAL_WEIGHT = 10;

    private RecommendationWeights() {
    }
}
