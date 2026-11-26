package com.loan.nexora.dto;

import com.loan.nexora.entity.InstallmentStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class InstallmentResponse {
    private Integer installmentNumber;
    private LocalDate dueDate;
    private BigDecimal emiAmount;
    private BigDecimal principalComponent;
    private BigDecimal interestComponent;
    private BigDecimal remainingPrincipal;
    private BigDecimal amountPaid;
    private InstallmentStatus status;
}
