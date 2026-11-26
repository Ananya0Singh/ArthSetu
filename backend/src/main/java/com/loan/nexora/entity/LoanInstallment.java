package com.loan.nexora.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One row of the reducing-balance repayment schedule. */
@Entity
@Table(name = "loan_installments")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoanInstallment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "loan_account_id", nullable = false)
    private LoanAccount loanAccount;

    @Column(nullable = false) private Integer installmentNumber;
    @Column(nullable = false) private LocalDate dueDate;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal emiAmount;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal principalComponent;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal interestComponent;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal remainingPrincipal;

    @Column(nullable = false, precision = 19, scale = 2) @Builder.Default private BigDecimal paidPrincipal = BigDecimal.ZERO;
    @Column(nullable = false, precision = 19, scale = 2) @Builder.Default private BigDecimal paidInterest = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private InstallmentStatus status = InstallmentStatus.SCHEDULED;

    private LocalDate paidDate;
    /** Set once an upcoming-EMI reminder was created, so the scheduler never repeats it. */
    private java.time.LocalDateTime reminderSentAt;
}
