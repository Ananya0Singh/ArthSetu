package com.loan.nexora.dto;

import com.loan.nexora.entity.LoanAccountStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class LoanAccountResponse {
    private Long id;
    private Long applicationId;
    private String applicationNumber;
    private String schemeName;
    private LoanAccountStatus loanStatus;
    private BigDecimal approvedAmount;
    private BigDecimal disbursedAmount;
    private BigDecimal interestRate;
    private Integer tenureMonths;
    private BigDecimal emiAmount;
    private BigDecimal totalInterest;
    private BigDecimal totalRepayment;
    private BigDecimal outstandingPrincipal;
    private BigDecimal totalAmountRepaid;
    private BigDecimal remainingAmount;
    private int emisRemaining;
    private int totalInstallments;
    private int paidInstallments;
    private com.loan.nexora.entity.ApplicationStatus applicationStatus;
    private LocalDate disbursementDate;
    private LocalDate loanStartDate;
    private LocalDate nextEmiDate;
    private BigDecimal nextEmiAmount;
    private LocalDate maturityDate;
    @Builder.Default
    private String notice = "PROTOTYPE: simulated loan tracking only. No real bank loan, payment gateway or money transfer is involved.";
}
