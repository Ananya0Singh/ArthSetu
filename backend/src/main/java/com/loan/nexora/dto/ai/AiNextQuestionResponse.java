package com.loan.nexora.dto.ai;

import com.loan.nexora.entity.QuestionType;
import lombok.*;
import java.util.List;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class AiNextQuestionResponse {
    private boolean complete;
    private String questionKey;
    private String questionText;
    private QuestionType questionType;
    private List<String> options;
    private boolean aiPhrased;
    /** True when Groq selected this question (validated by the backend); false for the backend fallback. */
    private boolean aiSelected;
    private String category;
    /** Set when the loan category is still unknown and the user must clarify it. */
    private String assistantMessage;
}
