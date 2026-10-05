package com.loan.nexora.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * A purely informational comparison, NEVER an eligibility or approval
 * decision — see SchemeRecommendationService/CalculatorService for why
 * this must never be phrased as "eligible" or "approved".
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AffordabilityInfo {
    private BigDecimal monthlyIncome;
    private BigDecimal monthlyExpenses;
    private BigDecimal existingEmi;
    private BigDecimal availableMonthlyIncome;
    private BigDecimal remainingAfterEmi;
    private String message;
}
