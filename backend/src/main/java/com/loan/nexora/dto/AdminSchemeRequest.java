
package com.loan.nexora.dto;

import com.loan.nexora.entity.SchemeType;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** ADMIN-only create/update payload for a loan scheme definition. */
@Data
public class AdminSchemeRequest {

    @NotBlank
    @Size(max = 60)
    private String schemeCode;

    @NotBlank
    @Size(max = 200)
    private String schemeName;

    @NotNull
    private SchemeType schemeType;

    @Size(max = 2000)
    private String description;

    // Family income eligibility limits
    @PositiveOrZero
    private BigDecimal minFamilyIncome;

    @PositiveOrZero
    private BigDecimal maxFamilyIncome;

    // Nullable loan limits: NULL means not specified
    @Positive
    private BigDecimal minLoanAmount;

    @Positive
    private BigDecimal maxLoanAmount;

    // Nullable financial information
    @DecimalMin("0.0")
    @DecimalMax("100.0")
    private Double interestRate;

    @PositiveOrZero
    private Integer moratoriumMonths;

    // Additional scheme information
    @Size(max = 500)
    private String interestRateNote;

    @Size(max = 500)
    private String moratoriumNote;

    @Size(max = 1000)
    private String subsidyNote;

    @PositiveOrZero
    private BigDecimal maxProjectCost;

    // Source and verification details
    @Size(max = 255)
    private String sourceName;

    @Size(max = 1000)
    private String sourceUrl;

    private LocalDateTime lastVerifiedAt;

    private Boolean active;
}
