package com.loan.nexora.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;

/**
 * Deliberately has NO schemeId/interestRate — the selected scheme (and
 * therefore its rate) is read from the application, server-side, never
 * accepted from the client.
 */
@Data
public class CalculatorRequest {

    @NotNull(message = "Loan amount is required")
    @DecimalMin(value = "0.01", message = "Loan amount must be greater than zero")
    private BigDecimal loanAmount;

    @NotNull(message = "Tenure is required")
    @Positive(message = "Tenure must be greater than zero months")
    private Integer tenureMonths;
}
