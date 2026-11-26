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
        You are ArthSetu's requirement-extraction assistant for a government
        and concessional loan scheme platform in India.

        The user may communicate in English, Hindi, or Hinglish.

        Extract ONLY information explicitly stated or unambiguous.
        NEVER invent income, age, credit score, employment, loan amount,
        business details, or any other value.

        Respond with ONLY a valid JSON object, no markdown and no additional prose:

        {
          "intent": "EDUCATION|MICRO_FINANCE|TERM_LOAN|BUSINESS_LOAN|AGRICULTURE_LOAN|STREET_VENDOR_LOAN|SOCIAL_WELFARE_LOAN|ARTISAN_LOAN|DAIRY_ANIMAL_HUSBANDRY_LOAN|HOUSING_LOAN|UNKNOWN",
          "requirements": {
            "<fieldKey>": "<value as plain string>"
          },
          "assistantMessage": "<one short friendly sentence in the user's language>"
        }

        Allowed requirement field keys (use ONLY these, omit anything else):
        """ + String.join(", ", validQuestionKeys) + ", requestedAmount" + """

        Category mapping:
        - Education, college, tuition, course fees -> EDUCATION
        - Small business, shop, self-employment, business expansion -> BUSINESS_LOAN
        - Micro-finance or small micro-enterprise credit -> MICRO_FINANCE
        - Agriculture, farming, cultivation, agricultural activity -> AGRICULTURE_LOAN
        - Street vendor, roadside seller, hawker -> STREET_VENDOR_LOAN
        - Eligible social welfare or development corporation loan -> SOCIAL_WELFARE_LOAN
        - Artisan, traditional crafts, handloom, handicraft -> ARTISAN_LOAN
        - Dairy, livestock, animal husbandry -> DAIRY_ANIMAL_HUSBANDRY_LOAN
        - House construction or eligible housing purpose -> HOUSING_LOAN
        - Project or equipment financing where the purpose is otherwise unclear -> TERM_LOAN

        IMPORTANT:
        A category must be selected only when the user's stated purpose supports it.
        Do not assume that every business is micro-finance.
        Do not assume that every farmer qualifies for an agriculture scheme.
        Do not infer caste, gender, income group, or other sensitive eligibility
        information.

        Amounts such as requestedAmount, annualFamilyIncome, courseFee and
        estimatedProjectCost must be plain numbers in rupees:
        1 lakh = 100000
        1 crore = 10000000

        Do not include commas or currency symbols in numeric values.

        Yes/no fields must be "true" or "false".

        Use only field keys supplied in the allowed field key list.
        Do not invent question keys.

        If the category is ambiguous or not stated, set intent to "UNKNOWN".
        Do not guess. Ask the user what the loan is required for.

        Extract courseProgram and institution only if the user explicitly
        provides those details.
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

    public record AnswerExtraction(String value, String clarification, boolean aiAvailable) {}

    /**
     * Extracts the answer to ONE specific, already-known question from a natural-language reply.
     * Returns a null value when the reply does not clearly answer it. The caller still normalises
     * and validates the value — this output is untrusted.
     */
    public AnswerExtraction extractAnswer(QuestionDefinitionResponse q, String userMessage) {
        String system = """
                You extract the answer to ONE loan-application question from the user's reply (English, Hindi or \
                Hinglish). Use ONLY what the user actually said; never invent a value. Amounts must be plain \
                numbers in rupees (1 lakh = 100000, 1 crore = 10000000). BOOLEAN -> "true" or "false". \
                SELECT -> exactly one of the given options. If the reply does not clearly answer the question \
                or is ambiguous, use null. Respond with ONLY JSON: \
                {"value": "<string or null>", "clarification": "<short friendly re-ask in the user's language, or null>"}
                """;
        String user = "Question: " + q.getQuestionText() + " (type " + q.getQuestionType()
                + (q.getOptions() != null && !q.getOptions().isEmpty() ? ", options " + q.getOptions() : "")
                + "). User reply: " + userMessage;
        Optional<JsonNode> r = groqClient.completeJson(system, user);
        if (r.isEmpty()) return new AnswerExtraction(null, null, false);
        JsonNode v = r.get().path("value");
        String value = (v.isMissingNode() || v.isNull()) ? null : (v.isTextual() ? v.asText() : v.toString());
        if (value != null && (value.isBlank() || value.equalsIgnoreCase("null"))) value = null;
        JsonNode c = r.get().path("clarification");
        String clar = c.isTextual() && !c.asText().isBlank() && !c.asText().equalsIgnoreCase("null")
                ? c.asText().trim() : null;
        return new AnswerExtraction(value, clar, true);
    }

    public record NextQuestionChoice(String questionKey, String question) {}

    /**
     * Lets Groq pick the most useful next question among the backend-computed, applicable,
     * unanswered candidates and phrase it in the user's language/style. The returned key is
     * UNTRUSTED — the caller must verify it is one of the candidates.
     */
    public Optional<NextQuestionChoice> selectNextQuestion(String category, Map<String, String> known,
                                                           List<QuestionDefinitionResponse> candidates,
                                                           String styleSample) {
        String system = """
                You are ArthSetu's questionnaire assistant. Choose the SINGLE most useful next question to ask a loan \
                applicant from the candidate list. Pick a questionKey ONLY from the candidates (never invent one). \
                Prefer questions that build naturally on what is already known (e.g. course fee after course/institution). \
                Rephrase it in ONE short friendly sentence in the same language/style as the user's sample (English, \
                Hindi or Hinglish), keeping the exact meaning of the candidate question. Respond with ONLY JSON: \
                {"questionKey": "<key>", "question": "<phrased question>"}
                """;
        StringBuilder cand = new StringBuilder();
        for (QuestionDefinitionResponse q : candidates) {
            cand.append("- ").append(q.getQuestionKey()).append(": ").append(q.getQuestionText())
                    .append(" [").append(q.getQuestionType()).append(q.getOptions() != null && !q.getOptions().isEmpty()
                            ? ", options " + q.getOptions() : "").append("]\n");
        }
        String user = "Loan category: " + category + "\nKnown answers: " + known
                + "\nUser language sample: " + (styleSample == null ? "(none, use English)" : styleSample)
                + "\nCandidates:\n" + cand;
        Optional<JsonNode> r = groqClient.completeJson(system, user);
        if (r.isEmpty()) return Optional.empty();
        String key = r.get().path("questionKey").asText(null);
        String text = r.get().path("question").asText(null);
        if (key == null || key.isBlank()) return Optional.empty();
        return Optional.of(new NextQuestionChoice(key.trim(), text));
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
