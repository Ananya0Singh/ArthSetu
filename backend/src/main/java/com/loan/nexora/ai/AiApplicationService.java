package com.loan.nexora.ai;

import com.loan.nexora.dto.*;
import com.loan.nexora.dto.ai.*;
import com.loan.nexora.exception.BadRequestException;
import com.loan.nexora.service.LoanApplicationService;
import com.loan.nexora.service.QuestionnaireService;
import com.loan.nexora.service.SchemeRecommendationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

/**
 * Orchestrates Groq assistance against the EXISTING, authoritative
 * questionnaire/recommendation services — never bypasses their
 * ownership checks, validation, or status rules. Every public method
 * here delegates persistence to a public method on an existing service
 * (LoanApplicationService/QuestionnaireService), so ownership and
 * DRAFT-only edit rules are enforced exactly as they already are
 * everywhere else in ArthSetu.
 */
@Service
@RequiredArgsConstructor
public class AiApplicationService {

    private final AiService aiService;
    private final LoanApplicationService loanApplicationService;
    private final QuestionnaireService questionnaireService;
    private final SchemeRecommendationService schemeRecommendationService;


    private static final Set<String> CATEGORIES = Set.of(
            "EDUCATION",
            "MICRO_FINANCE",
            "TERM_LOAN",
            "BUSINESS_LOAN",
            "AGRICULTURE_LOAN",
            "STREET_VENDOR_LOAN",
            "SOCIAL_WELFARE_LOAN",
            "ARTISAN_LOAN",
            "DAIRY_ANIMAL_HUSBANDRY_LOAN",
            "HOUSING_LOAN"
    );

    private static final String CLARIFY_CATEGORY =
            "What type of loan do you need? For example: education, "
                    + "small business, agriculture, street vending, social welfare, "
                    + "artisan work, dairy or animal husbandry, housing, or a project/equipment loan. "
                    + "Please tell me the purpose of your loan. "
                    + "/ Aapko kis kaam ke liye loan chahiye? Padhai, business, kheti, "
                    + "street vending, artisan work, dairy, housing ya kisi project ke liye?";

    /** Converts AI category wording into the exact category values used by ArthSetu. */
    static String toCategory(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }

        String category = raw.trim()
                .toUpperCase(Locale.ROOT)
                .replaceAll("[\\s-]+", "_");

        // Existing category aliases: preserve compatibility with old applications.
        return switch (category) {
            case "EDUCATION_LOAN", "EDUCATION" -> "EDUCATION";
            case "MICRO_FINANCE_LOAN", "MICRO_FINANCE" -> "MICRO_FINANCE";

            // Existing and new categories.
            case "TERM_LOAN",
                 "BUSINESS_LOAN",
                 "AGRICULTURE_LOAN",
                 "STREET_VENDOR_LOAN",
                 "SOCIAL_WELFARE_LOAN",
                 "ARTISAN_LOAN",
                 "DAIRY_ANIMAL_HUSBANDRY_LOAN",
                 "HOUSING_LOAN" -> category;

            // Natural-language aliases.
            case "BUSINESS", "SMALL_BUSINESS" -> "BUSINESS_LOAN";
            case "AGRICULTURE", "FARMING", "AGRICULTURAL_LOAN" -> "AGRICULTURE_LOAN";
            case "STREET_VENDOR", "VENDOR_LOAN" -> "STREET_VENDOR_LOAN";
            case "SOCIAL_WELFARE" -> "SOCIAL_WELFARE_LOAN";
            case "ARTISAN", "ARTISAN_WORK" -> "ARTISAN_LOAN";
            case "DAIRY", "ANIMAL_HUSBANDRY" -> "DAIRY_ANIMAL_HUSBANDRY_LOAN";
            case "HOUSING", "HOME_LOAN" -> "HOUSING_LOAN";

            default -> null;
        };
    }


    @Transactional
    public AiRequirementResponse processRequirement(Long applicationId, AiRequirementRequest request) {
        questionnaireService.assertEditable(applicationId); // ownership + DRAFT
        String message = request.getMessage().trim();

        AiService.ExtractionResult extraction =
                aiService.extractRequirement(message, questionnaireService.getAllActiveQuestionKeys());

        Map<String, String> savedFields = new LinkedHashMap<>();
        Map<String, String> rejected = new LinkedHashMap<>();
        Map<String, String> extracted = new LinkedHashMap<>(extraction.requirements());

        // 1. Category — only set by AI when the application has none yet, so a stray AI
        //    guess can never wipe existing answers by switching category.
        String category = questionnaireService.getApplicationCategory(applicationId);
        if (category == null) {
            String aiCategory = toCategory(extracted.get(QuestionnaireService.CATEGORY_QUESTION_KEY));
            if (aiCategory == null) aiCategory = toCategory(extraction.intent());
            if (aiCategory != null) {
                Map<String, String> r = new LinkedHashMap<>();
                savedFields.putAll(questionnaireService.submitBestEffort(applicationId,
                        Map.of(QuestionnaireService.CATEGORY_QUESTION_KEY, aiCategory), r));
                category = questionnaireService.getApplicationCategory(applicationId);
            }
        }
        extracted.remove(QuestionnaireService.CATEGORY_QUESTION_KEY);

        // 2. requestedAmount -> LoanApplicationEntity.amountRequested (not a dynamic question).
        String requestedAmount = extracted.remove("requestedAmount");
        if (requestedAmount != null) {
            AnswerNormalizer.parseAmount(requestedAmount).ifPresent(amount -> {
                try {
                    UpdateLoanApplicationRequest amountUpdate = new UpdateLoanApplicationRequest();
                    amountUpdate.setAmountRequested(amount);
                    loanApplicationService.updateApplication(applicationId, amountUpdate);
                    savedFields.put("requestedAmount", amount.stripTrailingZeros().toPlainString());
                } catch (Exception ignored) {
                    // One bad AI value must not break the rest of the capture.
                }
            });
        }

        // 3. Remaining fields: only questions applicable to THIS category, normalised and validated.
        Map<String, QuestionDefinitionResponse> applicable = new LinkedHashMap<>();
        questionnaireService.getApplicableQuestions(applicationId).forEach(q -> applicable.put(q.getQuestionKey(), q));
        Map<String, String> toSave = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : extracted.entrySet()) {
            QuestionDefinitionResponse q = applicable.get(e.getKey());
            if (q == null) continue; // e.g. education field for a business loan, or category unknown
            AnswerNormalizer.normalize(q, e.getValue()).ifPresent(v -> toSave.put(e.getKey(), v));
        }
        savedFields.putAll(questionnaireService.submitBestEffort(applicationId, toSave, rejected));

        AiNextQuestionResponse next = buildNextQuestion(applicationId, message);
        String assistantMessage = extraction.assistantMessage();
        if (next.getAssistantMessage() != null && (assistantMessage == null || category == null)) {
            assistantMessage = assistantMessage != null && !assistantMessage.isBlank()
                    ? assistantMessage : next.getAssistantMessage();
        }

        List<String> missing = questionnaireService.getApplicableQuestions(applicationId).stream()
                .filter(QuestionDefinitionResponse::isRequired)
                .filter(q -> q.getAnswerValue() == null)
                .map(QuestionDefinitionResponse::getQuestionKey)
                .toList();

        return AiRequirementResponse.builder()
                .intent(extraction.intent())
                .savedFields(savedFields)
                .missingInformation(missing)
                .assistantMessage(assistantMessage)
                .aiAvailable(extraction.aiAvailable())
                .category(category)
                .complete(next.isComplete())
                .nextQuestion(next)
                .build();
    }

    /** Natural-language answer to a specific question: normalise -> (Groq only if needed) -> validate -> save -> next. */
    @Transactional
    public AiAnswerResponse processAnswer(Long applicationId, AiAnswerRequest request) {
        questionnaireService.assertEditable(applicationId);
        String message = request.getMessage().trim();

        if (request.getQuestionKey() == null || request.getQuestionKey().isBlank()) {
            AiRequirementResponse r = processRequirement(applicationId, toRequirement(message));
            return AiAnswerResponse.builder().savedFields(r.getSavedFields()).rejectedFields(Map.of())
                    .assistantMessage(r.getAssistantMessage()).complete(r.isComplete())
                    .nextQuestion(r.getNextQuestion()).aiAvailable(r.isAiAvailable()).build();
        }

        QuestionDefinitionResponse q = questionnaireService.getApplicableQuestions(applicationId).stream()
                .filter(x -> x.getQuestionKey().equals(request.getQuestionKey()))
                .findFirst()
                .orElseThrow(() -> new BadRequestException(
                        "Question is not applicable to this application: " + request.getQuestionKey()));

        boolean aiAvailable = true;
        String clarification = null;
        Optional<String> value = Optional.empty();

        boolean shortText = q.getQuestionType() == com.loan.nexora.entity.QuestionType.TEXT
                && message.split("\\s+").length <= 5;
        if (shortText) {
            value = AnswerNormalizer.normalize(q, message.replaceAll("[.!\\s]+$", "")); // no AI needed
        } else if (q.getQuestionType() != com.loan.nexora.entity.QuestionType.TEXT) {
            value = AnswerNormalizer.normalize(q, message); // "6 lakh", "yes", "haan" ... handled in backend
        }
        if (value.isEmpty()) {
            AiService.AnswerExtraction ex = aiService.extractAnswer(q, message);
            aiAvailable = ex.aiAvailable();
            clarification = ex.clarification();
            value = AnswerNormalizer.normalize(q, ex.value());
            if (value.isEmpty() && !aiAvailable && q.getQuestionType() == com.loan.nexora.entity.QuestionType.TEXT) {
                value = AnswerNormalizer.normalize(q, message); // Groq down: keep the user's own words
            }
        }

        Map<String, String> saved = new LinkedHashMap<>();
        Map<String, String> rejected = new LinkedHashMap<>();
        if (value.isPresent()) {
            saved.putAll(questionnaireService.submitBestEffort(applicationId, Map.of(q.getQuestionKey(), value.get()), rejected));
        } else {
            rejected.put(q.getQuestionKey(), "Could not understand a clear answer");
        }

        AiNextQuestionResponse next = buildNextQuestion(applicationId, message);
        String assistantMessage = saved.isEmpty()
                ? (clarification != null ? clarification
                    : "Sorry, I couldn't understand that. " + q.getQuestionText())
                : null;

        return AiAnswerResponse.builder()
                .savedFields(saved).rejectedFields(rejected)
                .assistantMessage(assistantMessage)
                .complete(next.isComplete())
                .nextQuestion(saved.isEmpty() ? sameQuestion(applicationId, q) : next)
                .aiAvailable(aiAvailable)
                .build();
    }

    private AiRequirementRequest toRequirement(String message) {
        AiRequirementRequest r = new AiRequirementRequest();
        r.setMessage(message);
        return r;
    }

    private AiNextQuestionResponse sameQuestion(Long applicationId, QuestionDefinitionResponse q) {
        return AiNextQuestionResponse.builder().complete(false).questionKey(q.getQuestionKey())
                .questionText(q.getQuestionText()).questionType(q.getQuestionType()).options(q.getOptions())
                .category(questionnaireService.getApplicationCategory(applicationId)).build();
    }

    public AiNextQuestionResponse getNextQuestion(Long applicationId, String styleSample) {
        return buildNextQuestion(applicationId, styleSample);
    }

    /**
     * Backend decides WHICH questions are candidates (applicable + required + unanswered);
     * Groq may only choose/phrase among them, and its answer is verified before use.
     */
    private AiNextQuestionResponse buildNextQuestion(Long applicationId, String styleSample) {
        List<QuestionDefinitionResponse> applicable = questionnaireService.getApplicableQuestions(applicationId);
        String category = questionnaireService.getApplicationCategory(applicationId);

        List<QuestionDefinitionResponse> candidates = applicable.stream()
                .filter(QuestionDefinitionResponse::isRequired)
                .filter(q -> q.getAnswerValue() == null)
                .sorted(Comparator.comparing(QuestionDefinitionResponse::getDisplayOrder))
                .toList();

        if (candidates.isEmpty()) {
            return AiNextQuestionResponse.builder().complete(questionnaireService.isQuestionnaireComplete(applicationId))
                    .category(category).build();
        }

        // Category unknown: never guess, always clarify first (the category question is a DB question).
        if (category == null) {
            QuestionDefinitionResponse cq = candidates.stream()
                    .filter(q -> q.getQuestionKey().equals(QuestionnaireService.CATEGORY_QUESTION_KEY))
                    .findFirst().orElse(candidates.get(0));
            return toResponse(cq, cq.getQuestionText(), false, false, null, CLARIFY_CATEGORY);
        }

        QuestionDefinitionResponse fallback = candidates.get(0);
        if (candidates.size() == 1) { // nothing to choose -> no Groq call
            return toResponse(fallback, fallback.getQuestionText(), false, false, category, null);
        }

        Map<String, String> known = new LinkedHashMap<>();
        applicable.stream().filter(q -> q.getAnswerValue() != null)
                .forEach(q -> known.put(q.getQuestionKey(), q.getAnswerValue()));

        Optional<AiService.NextQuestionChoice> choice =
                aiService.selectNextQuestion(category, known, candidates, styleSample);
        if (choice.isPresent()) {
            String key = choice.get().questionKey();
            Optional<QuestionDefinitionResponse> picked = candidates.stream()
                    .filter(q -> q.getQuestionKey().equals(key)).findFirst(); // must be applicable + unanswered
            if (picked.isPresent()) {
                String text = choice.get().question();
                boolean usable = text != null && !text.isBlank() && text.length() <= 300;
                return toResponse(picked.get(), usable ? text.trim() : picked.get().getQuestionText(),
                        usable, true, category, null);
            }
        }
        return toResponse(fallback, fallback.getQuestionText(), false, false, category, null);
    }

    private AiNextQuestionResponse toResponse(QuestionDefinitionResponse q, String text, boolean phrased,
                                              boolean selected, String category, String assistantMessage) {
        return AiNextQuestionResponse.builder().complete(false).questionKey(q.getQuestionKey())
                .questionText(text).questionType(q.getQuestionType()).options(q.getOptions())
                .aiPhrased(phrased).aiSelected(selected).category(category).assistantMessage(assistantMessage).build();
    }

    public List<AiExplainedRecommendationResponse> getExplainedRecommendations(Long applicationId) {
        List<SchemeRecommendationResponse> recommendations = schemeRecommendationService.getRecommendations(applicationId);
        // Cost control: only explain the top few, not every active scheme.
        return recommendations.stream().limit(3).map(r -> {
            List<String> reasonTexts = r.getReasons() == null ? List.of()
                    : r.getReasons().stream().map(SchemeRecommendationReason::getMessage).toList();
            String explanation = aiService.explainRecommendation(
                    r.getSchemeName(), r.getMatchStatus().name(), r.getMatchScore(), reasonTexts);
            return AiExplainedRecommendationResponse.builder()
                    .schemeId(r.getSchemeId())
                    .schemeName(r.getSchemeName())
                    .matchStatus(r.getMatchStatus())
                    .matchScore(r.getMatchScore())
                    .reasons(reasonTexts)
                    .aiExplanation(explanation)
                    .build();
        }).toList();
    }
}
