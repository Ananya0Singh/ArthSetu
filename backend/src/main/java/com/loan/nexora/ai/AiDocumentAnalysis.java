package com.loan.nexora.ai;

import java.util.List;
import java.util.Map;

/** Validated (sanitised) Groq document analysis. All fields are already bounded/cleaned by the backend. */
public record AiDocumentAnalysis(
        String documentTypeDetected,
        Boolean readable,
        Map<String, String> extractedData,
        Double confidence,
        List<String> issues,
        List<String> warnings,
        String summary) {
}
