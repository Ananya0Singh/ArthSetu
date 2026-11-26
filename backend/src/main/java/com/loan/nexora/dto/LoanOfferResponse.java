package com.loan.nexora.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Approved loan terms shown to the customer before (prototype) acceptance. */
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class LoanOfferResponse {
    private Long applicationId;
    private String applicationNumber;
    private String schemeName;
    private BigDecimal amountRequested;
    private BigDecimal approvedAmount;
    private BigDecimal interestRate;
    private Integer tenureMonths;
    private BigDecimal estimatedEmi;
    private BigDecimal totalInterest;
    private BigDecimal totalRepayment;
    private boolean accepted;
    private LocalDateTime acceptedAt;
    @Builder.Default
    private String notice = "PROTOTYPE acceptance only. This is not a legally valid digital signature or e-sign and no real bank loan is created.";
}
