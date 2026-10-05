package com.loan.nexora.dto;

import com.loan.nexora.entity.QuestionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * A question the frontend should render, with enough information to
 * build the field dynamically (type, required-ness, order, options)
 * plus any value the applicant has already answered (for prefilling).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuestionDefinitionResponse {
    private Long id;
    private String questionKey;
    private String questionText;
    private QuestionType questionType;
    private boolean required;
    private Integer displayOrder;
    /** Null for common questions. */
    private String category;
    /** Only populated for SELECT/MULTI_SELECT. */
    private List<String> options;
    /** The applicant's previously saved answer, if any — null otherwise. */
    private String answerValue;
}
