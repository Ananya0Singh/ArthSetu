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
}
