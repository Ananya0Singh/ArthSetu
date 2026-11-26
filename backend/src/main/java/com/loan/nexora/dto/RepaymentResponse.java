package com.loan.nexora.dto;

import com.loan.nexora.entity.InstallmentStatus;
import com.loan.nexora.entity.PaymentMethod;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class RepaymentResponse {
    private Long id;
    private String paymentReference;
    private LocalDate paymentDate;
    private BigDecimal amount;
    private BigDecimal principalComponent;
    private BigDecimal interestComponent;
    private PaymentMethod paymentMethod;
    private InstallmentStatus paymentStatus;
    private LocalDateTime recordedAt;
    /** True for the most recently recorded payment. */
    private boolean latest;
    @Builder.Default
    private boolean simulated = true;
}
