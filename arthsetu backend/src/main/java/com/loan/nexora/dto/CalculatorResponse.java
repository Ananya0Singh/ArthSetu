package com.loan.nexora.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CalculatorResponse {
    private Long applicationId;
    private Long schemeId;
    private String schemeName;

    private BigDecimal loanAmount;
    private BigDecimal annualInterestRate;
    private Integer tenureMonths;

    private BigDecimal monthlyEmi;
    private BigDecimal totalInterest;
    private BigDecimal totalRepayment;
    private Integer moratoriumMonths;

    /** Always true — these are estimates based on configured scheme data, never an official schedule. */
    @Builder.Default
    private boolean isEstimate = true;

    private LocalDateTime calculatedAt;

    /** Null if the questionnaire doesn't have monthlyIncome/monthlyExpenses/existingEmi answered. */
    private AffordabilityInfo affordability;
}
