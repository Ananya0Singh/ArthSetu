package com.loan.nexora.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Master list of documents required for a given loan scheme
 * (e.g. PAN Card, Aadhaar, Salary Slips). Seeded/managed data for now;
 * a future Admin module will manage these via API. This checklist is
 * scaffolding only in Phase 2 — no document-consent/checklist UX flow
 * has been wired up yet.
 */
@Entity
@Table(name = "required_documents")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RequiredDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "loan_scheme_id", nullable = false)
    private LoanScheme loanScheme;

    @Column(nullable = false)
    private String documentName;

    @Column(nullable = false)
    @Builder.Default
    private boolean mandatory = true;

    /**
     * Phase 8: optional condition. When both are set, this document is only required if the
     * application's questionnaire answer for requiredWhenAnswerKey equals requiredWhenAnswerValue
     * (e.g. scStatus = true -> CASTE_CERTIFICATE). Null = always applicable. The questionnaire is
     * never asked twice: the answer already captured is reused.
     */
    @Column(length = 100)
    private String requiredWhenAnswerKey;

    @Column(length = 200)
    private String requiredWhenAnswerValue;
}
