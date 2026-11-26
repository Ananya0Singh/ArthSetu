package com.loan.nexora.dto.ai;

import com.loan.nexora.entity.MatchStatus;
import lombok.*;
import java.util.List;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class AiExplainedRecommendationResponse {
    private Long schemeId;
    private String schemeName;
    private MatchStatus matchStatus;
    private int matchScore;
    private List<String> reasons;
    /** Null if Groq was unavailable — reasons above are always the authoritative explanation. */
    private String aiExplanation;
}
