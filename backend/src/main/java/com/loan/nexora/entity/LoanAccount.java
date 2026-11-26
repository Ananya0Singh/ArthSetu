package com.loan.nexora.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * PROTOTYPE loan account created when an officer records a (simulated) disbursement for an APPROVED
 * application. It is a financial TRACKING record only: no real bank loan, money transfer or payment
 * gateway exists behind it.
 */
@Entity
@Table(name = "loan_accounts")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoanAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "loan_application_id", nullable = false, unique = true)
    private LoanApplicationEntity loanApplication;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "loan_scheme_id", nullable = false)
    private LoanScheme loanScheme;

    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal approvedAmount;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal disbursedAmount;
    @Column(nullable = false, precision = 9, scale = 4) private BigDecimal interestRate;
    @Column(nullable = false) private Integer tenureMonths;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal emiAmount;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal totalInterest;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal totalRepayment;

    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal outstandingPrincipal;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal totalAmountRepaid;
    /** Total still to be repaid (principal + interest) across unpaid installments. */
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal remainingAmount;

    private LocalDate disbursementDate;
    private LocalDate emiStartDate;
    private LocalDate nextEmiDate;
    private LocalDate maturityDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LoanAccountStatus loanStatus;

    @Column(nullable = false, updatable = false) private LocalDateTime createdAt;
    @Column(nullable = false) private LocalDateTime updatedAt;

    @PrePersist protected void onCreate() { createdAt = LocalDateTime.now(); updatedAt = createdAt; }
    @PreUpdate protected void onUpdate() { updatedAt = LocalDateTime.now(); }
}
