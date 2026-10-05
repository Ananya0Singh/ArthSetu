package com.loan.nexora.dto;

import com.loan.nexora.entity.MatchStatus;
import com.loan.nexora.entity.SchemeType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SchemeRecommendationResponse {
    private Long schemeId;
    private String schemeName;
    private SchemeType schemeType;
    private String description;

    private Double interestRate;
    private BigDecimal maxLoanAmount;
    private Integer moratoriumMonths;

    /** ArthSetu's own compatibility assessment — never a guarantee of approval. */
    private MatchStatus matchStatus;

    /** ArthSetu's own 0–100 compatibility score, not a government ranking. */
    private int matchScore;

    private List<SchemeRecommendationReason> reasons;
}
