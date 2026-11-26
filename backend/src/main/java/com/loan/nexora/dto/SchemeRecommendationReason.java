package com.loan.nexora.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One explained factor behind a recommendation — matched (✓) or
 * unmatched (✗) — so the user understands *why*, not just a bare score.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SchemeRecommendationReason {
    private boolean matched;
    private String message;
}
