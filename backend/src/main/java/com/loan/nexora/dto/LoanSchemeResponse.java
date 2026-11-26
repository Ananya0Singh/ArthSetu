
package com.loan.nexora.dto;

import com.loan.nexora.entity.EducationStatus;
import com.loan.nexora.entity.ProjectType;
import com.loan.nexora.entity.SchemeType;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoanSchemeResponse {

    private Long id;

    private String schemeCode;

    private String schemeName;

    private SchemeType schemeType;

    private String description;

    // Family income eligibility
    private BigDecimal minFamilyIncome;

    private BigDecimal maxFamilyIncome;

    // Loan and project limits
    private BigDecimal minLoanAmount;

    private BigDecimal maxLoanAmount;

    private BigDecimal maxProjectCost;

    // Interest information
    private Double interestRate;

    private String interestRateNote;

    // Moratorium information
    private Integer moratoriumMonths;

    private String moratoriumNote;

    // Subsidy information
    private String subsidyNote;

    // Eligibility criteria
    private Set<ProjectType> eligibleProjectTypes;

    private Set<EducationStatus> eligibleEducationStatuses;

    // Scheme source and verification
    private String sourceName;

    private String sourceUrl;

    private LocalDateTime lastVerifiedAt;

    private Boolean active;
}
