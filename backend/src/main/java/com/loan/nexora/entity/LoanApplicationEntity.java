package com.loan.nexora.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Represents a customer's loan application.
 * Named LoanApplicationEntity (rather than LoanApplication) to avoid a
 * naming clash with the Spring Boot main application class LoanApplication.java.
 */
@Entity
@Table(name = "loan_applications")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoanApplicationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Human-facing reference, e.g. ARTH-2026-000001. Generated server-side
     * by ApplicationNumberGenerator at creation time — never accepted from
     * the client.
     */
    @Column(nullable = false, unique = true)
    private String applicationNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /**
     * Null until the applicant selects a scheme from their recommendations
     * (or, for a power user, sets one directly via update). A draft
     * application legitimately has no scheme yet — everything that reads
     * this field must be null-safe.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "loan_scheme_id", nullable = true)
    private LoanScheme loanScheme;

    /**
     * The applicant's chosen assistance category (e.g. "EDUCATION",
     * "MICRO_FINANCE", "TERM_LOAN") — set by answering the reserved
     * "purposeCategory" common question (see QuestionnaireService).
     * Drives which conditional questions apply and acts as a first
     * compatibility gate in SchemeRecommendationService. Deliberately a
     * plain String (not tied to a Java enum) so the category vocabulary
     * stays configurable via QuestionDefinition data, not hardcoded.
     */
    private String category;

    /** Optional — set only once an officer starts reviewing (see OfficerApplicationService). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_officer_id")
    private LoanOfficer assignedOfficer;

    private LocalDateTime assignedAt;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amountRequested;

    /** Set by the officer on approval; always <= amountRequested. Loan accounts use THIS, never amountRequested. */
    @Column(precision = 19, scale = 2)
    private BigDecimal approvedAmount;

    /** Prototype loan-offer acceptance timestamp (not a legally valid e-signature). Disbursement requires it. */
    private LocalDateTime loanAcceptedAt;

    @Column(length = 2000)
    private String purpose;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private ApplicationStatus status = ApplicationStatus.DRAFT;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Column
    private LocalDateTime submittedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.status == null) {
            this.status = ApplicationStatus.DRAFT;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
