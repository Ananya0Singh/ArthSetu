package com.loan.nexora.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * Starts a DRAFT application. Deliberately does NOT accept a scheme —
 * the applicant picks one later, after the questionnaire/recommendation
 * flow (see SchemeRecommendationService). Does not accept
 * applicationNumber, userId, status or timestamps either; those are
 * always server-controlled.
 */
@Data
public class CreateLoanApplicationRequest {

    @NotNull(message = "Amount requested is required")
    @DecimalMin(value = "1", message = "Amount requested must be greater than zero")
    private BigDecimal amountRequested;

    @Size(max = 2000, message = "Purpose must be under 2000 characters")
    private String purpose;
}
