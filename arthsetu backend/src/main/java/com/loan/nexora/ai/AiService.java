package com.loan.nexora.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.loan.nexora.dto.QuestionDefinitionResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Controller-facing AI abstraction (Controller -> AiService -> GroqClient -> Groq API).
 * Owns prompt design and turns raw Groq output into validated, typed data the rest
 * of ArthSetu can trust. Groq NEVER decides eligibility/approval here — it only
 * extracts/phrases/explains; the existing rule-based engine and questionnaire
 * validation remain authoritative.
 */
@Service
@RequiredArgsConstructor
public class AiService {

    private static final Set<String> KNOWN_CATEGORIES = Set.of("EDUCATION", "MICRO_FINANCE", "TERM_LOAN");

    private final GroqClient groqClient;

    public record ExtractionResult(String intent, Map<String, String> requirements, String assistantMessage, boolean aiAvailable) {}

    /**
     * Extracts structured requirement fields from a free-text (English/
     * Hindi/Hinglish) message. Only returns fields Groq explicitly found —
     * never fabricates values. If Groq is unavailable, returns an empty,
     * clearly-marked result so the caller can fall back to the manual
     * questionnaire.
     */
    public ExtractionResult extractRequirement(String userMessage, Set<String> validQuestionKeys) {
        String system = """
                You are ArthSetu's requirement-extraction assistant for a government/concessional loan \
                scheme platform in India. The user writes in English, Hindi, or Hinglish.
                Extract ONLY information explicitly stated or unambiguous (e.g. "8 lakh" = 800000). \
                NEVER invent income, age, credit score, employment, or any value not stated.
                Respond with ONLY a JSON object, no prose, matching exactly:
                {"intent": "EDUCATION_LOAN|MICRO_FINANCE_LOAN|TERM_LOAN|UNKNOWN",
                 "requirements": {"<fieldKey>": "<value as plain string>", ...},
                 "assistantMessage": "<one short friendly sentence in the user's language/style>"}
                Allowed requirement field keys (use ONLY these, omit anything else): \
                """ + String.join(", ", validQuestionKeys) + ", requestedAmount" + """
                . requestedAmount must be a plain number (no commas/currency symbols). \
                If the category is ambiguous, set intent to "UNKNOWN" and ask for clarification in assistantMessage.
                """;

        Optional<JsonNode> result = groqClient.completeJson(system, userMessage);
        if (result.isEmpty()) {
            return new ExtractionResult("UNKNOWN", Map.of(), null, false);
        }

        JsonNode root = result.get();
        String intent = root.path("intent").asText("UNKNOWN");
        String assistantMessage = root.path("assistantMessage").asText(null);

        Map<String, String> requirements = new LinkedHashMap<>();
        JsonNode reqNode = root.path("requirements");
        if (reqNode.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> fields = reqNode.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> e = fields.next();
                String key = e.getKey();
                // Never trust unknown/untrusted fields from AI output.
                if (!validQuestionKeys.contains(key) && !key.equals("requestedAmount")) {
                    continue;
                }
                String value = e.getValue().isTextual() ? e.getValue().asText() : e.getValue().toString();
                if (value != null && !value.isBlank() && !value.equals("null")) {
                    requirements.put(key, value.trim());
                }
            }
        }

        String normalizedIntent = intent == null ? "UNKNOWN" : intent.toUpperCase(Locale.ROOT);
        return new ExtractionResult(normalizedIntent, requirements, assistantMessage, true);
    }

    /**
     * Phrases a known QuestionDefinition conversationally. Falls back to the
     * plain configured questionText if Groq is unavailable — the question
     * itself always comes from the database, never invented by AI.
     */
    public String phraseQuestion(QuestionDefinitionResponse question, Map<String, String> knownAnswers) {
        String system = """
                You rephrase ONE existing loan-application question for ArthSetu in a short, friendly, \
                conversational way (max 1 sentence). Do NOT change its meaning, do NOT add new questions, \
                do NOT ask for information not in the question. Reply with ONLY the rephrased question text, no quotes.
                """;
        String user = "Question: " + question.getQuestionText()
                + (question.getOptions() != null && !question.getOptions().isEmpty()
                    ? " Options: " + question.getOptions() : "")
                + ". Already known answers (for context only, do not re-ask): " + knownAnswers;

        return groqClient.completeText(system, user).orElse(question.getQuestionText());
    }

    /**
     * Converts an already-computed recommendation (score/reasons come from
     * the Java rule engine and are NOT altered here) into a friendly
     * explanation. Returns null if Groq is unavailable — callers must
     * display the existing reasons list regardless.
     */
    public String explainRecommendation(String schemeName, String matchStatus, int matchScore, List<String> reasons) {
        String system = """
                You explain, in 1-2 short sentences, why a loan scheme was or was not matched for a user, \
                based ONLY on the reasons given. Do NOT claim approval, guaranteed eligibility, or add new \
                reasons. Do NOT mention scores/percentages as official bank terms — frame it as ArthSetu's \
                own compatibility assessment. Reply with ONLY the explanation text.
                """;
        String user = "Scheme: " + schemeName + ". Status: " + matchStatus
                + ". ArthSetu compatibility score: " + matchScore + "/100. Reasons: " + reasons;

        return groqClient.completeText(system, user).orElse(null);
    }
}
