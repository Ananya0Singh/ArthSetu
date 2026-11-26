package com.loan.nexora.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * A configurable question in ArthSetu's dynamic questionnaire — data,
 * not a hardcoded Java field. A new question (for a new scheme category,
 * or a new common field) is added by inserting a row here, never by
 * editing this class.
 *
 * category == null means a COMMON question, shown to every applicant
 * regardless of what they need assistance for. A non-null category
 * (e.g. "EDUCATION", "MICRO_FINANCE", "TERM_LOAN") means a CONDITIONAL
 * question, only shown once the applicant's application has that
 * category set (see LoanApplicationEntity.category).
 *
 * questionKey is expected to be unique per category — the same key
 * (e.g. "projectType") may legitimately appear once per category with a
 * different configured option list, since a given application only ever
 * belongs to one category and so can only ever answer one of them.
 */
@Entity
@Table(name = "question_definitions")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuestionDefinition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String questionKey;

    @Column(nullable = false, length = 500)
    private String questionText;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private QuestionType questionType;

    @Column(nullable = false)
    @Builder.Default
    private boolean required = true;

    @Column(nullable = false)
    private Integer displayOrder;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    /** Null = common question. Non-null = conditional, scoped to that category. */
    private String category;

    /** Configured choices for SELECT/MULTI_SELECT; unused (empty) for other types. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "question_definition_options", joinColumns = @JoinColumn(name = "question_definition_id"))
    @Column(name = "option_value", length = 200)
    @OrderColumn(name = "option_order")
    @Builder.Default
    private List<String> options = new ArrayList<>();
}
