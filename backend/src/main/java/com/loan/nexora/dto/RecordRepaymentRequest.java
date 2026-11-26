package com.loan.nexora.dto;

import com.loan.nexora.entity.PaymentMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Records a SIMULATED payment (prototype). */
@Data
public class RecordRepaymentRequest {
    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
    private BigDecimal amount;
    /** Defaults to today; cannot be in the future. */
    private LocalDate paymentDate;
    private PaymentMethod paymentMethod;
}
