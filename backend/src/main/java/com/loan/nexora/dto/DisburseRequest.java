package com.loan.nexora.dto;

import jakarta.validation.constraints.DecimalMin;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Prototype (simulated) disbursement. Both fields optional: amount defaults to the approved amount, date to today. */
@Data
public class DisburseRequest {
    @DecimalMin(value = "0.01", message = "Disbursed amount must be greater than zero")
    private BigDecimal disbursedAmount;
    private LocalDate disbursementDate;
}
