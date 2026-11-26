package com.loan.nexora.dto.ai;

import lombok.*;
import java.util.Map;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class AiAnswerResponse {
    /** Values that passed backend validation and were saved. */
    private Map<String, String> savedFields;
    /** Values that were understood but rejected by validation (key -> reason). */
    private Map<String, String> rejectedFields;
    private String assistantMessage;
    private boolean complete;
    private AiNextQuestionResponse nextQuestion;
    private boolean aiAvailable;
}
