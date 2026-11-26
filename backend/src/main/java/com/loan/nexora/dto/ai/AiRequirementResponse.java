package com.loan.nexora.dto.ai;

import lombok.*;
import java.util.List;
import java.util.Map;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class AiRequirementResponse {
    private String intent;
    /** Only fields AI extracted AND the backend successfully validated/saved. */
    private Map<String, String> savedFields;
    private List<String> missingInformation;
    private String assistantMessage;
    /** False if Groq was unavailable — the manual questionnaire must still be used. */
    private boolean aiAvailable;
    /** Category now set on the application (EDUCATION / MICRO_FINANCE / TERM_LOAN), or null if still unknown. */
    private String category;
    private boolean complete;
    /** The next question to ask, so the client needs no extra round trip. */
    private AiNextQuestionResponse nextQuestion;
}
