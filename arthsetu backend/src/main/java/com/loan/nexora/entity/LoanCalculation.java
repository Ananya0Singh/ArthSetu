package com.loan.nexora.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One financial-calculator run. Rows are append-only: the latest row (highest id)
 * for the application's CURRENT scheme is "the" calculation; older rows are history.
 * Estimates only — never an official repayment schedule.
 */
@Entity
@Table(name = "loan_calculations")
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class LoanCalculation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "loan_application_id", nullable = false)
    private LoanApplicationEntity application;

    /** Scheme in force when calculated, so a calculation can't outlive a scheme change. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "loan_scheme_id", nullable = false)
    private LoanScheme loanScheme;

    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal loanAmount;
    @Column(nullable = false, precision = 9, scale = 4) private BigDecimal annualInterestRate;
    @Column(nullable = false) private Integer tenureMonths;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal monthlyEmi;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal totalInterest;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal totalRepayment;
    @Column(nullable = false) private Integer moratoriumMonths;
    @Column(nullable = false, updatable = false) private LocalDateTime calculatedAt;

    @PrePersist protected void onCreate() { this.calculatedAt = LocalDateTime.now(); }
}
