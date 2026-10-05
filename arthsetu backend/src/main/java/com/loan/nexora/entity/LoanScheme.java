package com.loan.nexora.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

/**
 * A government-backed / concessional loan or credit scheme that ArthSetu
 * can eventually recommend to a beneficiary (replaces the earlier,
 * incorrectly-generic "LoanType" concept — ArthSetu is not a general
 * personal/home/vehicle loan platform).
 */
@Entity
@Table(name = "loan_schemes")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoanScheme {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String schemeCode;

    @Column(nullable = false)
    private String schemeName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SchemeType schemeType;

    @Column(length = 2000)
    private String description;

    /**
     * Income-based eligibility bounds, assumed ANNUAL family income
     * (matching Questionnaire.annualFamilyIncome); nullable where a
     * scheme has no such limit configured — an absent bound is treated
     * as "no limit on that side", never as zero.
     */
    private BigDecimal minFamilyIncome;
    private BigDecimal maxFamilyIncome;

    @Column(nullable = false)
    private BigDecimal minLoanAmount;

    @Column(nullable = false)
    private BigDecimal maxLoanAmount;

    @Column(nullable = false)
    private Double interestRate;

    @Column(nullable = false)
    private Integer moratoriumMonths;

    /**
     * Configured project categories this scheme applies to. Empty means
     * "not configured / no restriction" — the matching engine skips this
     * criterion entirely rather than treating it as a failure.
     */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "loan_scheme_project_types", joinColumns = @JoinColumn(name = "loan_scheme_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "project_type")
    @Builder.Default
    private Set<ProjectType> eligibleProjectTypes = new HashSet<>();

    /**
     * Configured education statuses this scheme targets (relevant mainly
     * to education-related schemes). Empty means "not configured / no
     * restriction" — skipped by the matching engine, not scored as zero.
     */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "loan_scheme_education_statuses", joinColumns = @JoinColumn(name = "loan_scheme_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "education_status")
    @Builder.Default
    private Set<EducationStatus> eligibleEducationStatuses = new HashSet<>();

    /**
     * Provenance of this scheme's configured figures — for transparency
     * only, not used by the matching engine. All nullable: represent
     * "not yet verified against an official source" as null, never a
     * fabricated value.
     */
    private String sourceName;
    private String sourceUrl;
    private LocalDateTime lastVerifiedAt;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
