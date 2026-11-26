package com.loan.nexora.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * One applicant's answer to one QuestionDefinition, for one application.
 * This is the flexible replacement for the earlier hardcoded Questionnaire
 * entity — adding a new question never requires a new column here.
 *
 * answerValue is always stored as a String: NUMBER/DECIMAL as their
 * literal text form (parsed on read where a typed value is needed —
 * see SchemeRecommendationService), BOOLEAN as "true"/"false", DATE as
 * ISO-8601 (yyyy-MM-dd), SELECT as one configured option, and
 * MULTI_SELECT as a comma-separated list of configured options.
 */
@Entity
@Table(name = "questionnaire_answers")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuestionnaireAnswer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "loan_application_id", nullable = false)
    private LoanApplicationEntity application;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_definition_id", nullable = false)
    private QuestionDefinition questionDefinition;

    @Column(nullable = false, length = 2000)
    private String answerValue;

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
