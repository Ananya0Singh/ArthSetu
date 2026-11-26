package com.loan.nexora.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** Loan-level audit trail (LOAN_ACCOUNT_CREATED, DISBURSED, PAYMENT_RECEIVED, EMI_OVERDUE, LOAN_COMPLETED). */
@Entity
@Table(name = "loan_account_events")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoanAccountEvent {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "loan_account_id", nullable = false)
    private LoanAccount loanAccount;
    @Column(nullable = false, length = 50) private String eventType;
    @Column(length = 500) private String description;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "performed_by_user_id") private User performedBy;
    @Column(nullable = false, updatable = false) private LocalDateTime createdAt;
    @PrePersist protected void onCreate() { createdAt = LocalDateTime.now(); }
}
