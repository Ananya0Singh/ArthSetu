package com.loan.nexora.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * Partial update for a DRAFT application. Deliberately has NO schemeId —
 * scheme selection only happens through
 * POST /api/applications/{id}/recommendation/select, which recalculates
 * and verifies the recommendation; allowing scheme changes here would
 * let a customer bypass that check entirely.
 * id, applicationNumber, user, status, createdAt and submittedAt are
 * never accepted here.
 */
@Data
public class UpdateLoanApplicationRequest {

    @DecimalMin(value = "1", message = "Amount requested must be greater than zero")
    private BigDecimal amountRequested;

    @Size(max = 2000, message = "Purpose must be under 2000 characters")
    private String purpose;
}
