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
    private BigDecimal minFamilyIncome;
    private BigDecimal maxFamilyIncome;
    private BigDecimal minLoanAmount;
    private BigDecimal maxLoanAmount;
    private Double interestRate;
    private Integer moratoriumMonths;

    /** Empty means "no restriction configured", not "no valid project type". */
    private Set<ProjectType> eligibleProjectTypes;
    /** Empty means "no restriction configured", not "no valid education status". */
    private Set<EducationStatus> eligibleEducationStatuses;

    /** Provenance of the figures above; null where not yet verified against an official source. */
    private String sourceName;
    private String sourceUrl;
    private LocalDateTime lastVerifiedAt;
}
