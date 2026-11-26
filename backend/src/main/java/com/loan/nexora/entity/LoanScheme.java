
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

    // Family income eligibility limits
    private BigDecimal minFamilyIncome;

    private BigDecimal maxFamilyIncome;

    // Nullable financial fields
    // NULL means the value is not specified or not applicable
    private BigDecimal minLoanAmount;

    private BigDecimal maxLoanAmount;

    private Double interestRate;

    private Integer moratoriumMonths;

    // Additional scheme information
    @Column(length = 500)
    private String interestRateNote;

    @Column(length = 500)
    private String moratoriumNote;

    @Column(length = 1000)
    private String subsidyNote;

    @Column(precision = 15, scale = 2)
    private BigDecimal maxProjectCost;

    // Eligible project categories
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "loan_scheme_project_types",
            joinColumns = @JoinColumn(name = "loan_scheme_id")
    )
    @Enumerated(EnumType.STRING)
    @Column(name = "project_type")
    @Builder.Default
    private Set<ProjectType> eligibleProjectTypes = new HashSet<>();

    // Eligible education statuses
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "loan_scheme_education_statuses",
            joinColumns = @JoinColumn(name = "loan_scheme_id")
    )
    @Enumerated(EnumType.STRING)
    @Column(name = "education_status")
    @Builder.Default
    private Set<EducationStatus> eligibleEducationStatuses = new HashSet<>();

    // Scheme source and verification information
    private String sourceName;

    @Column(length = 1000)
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
