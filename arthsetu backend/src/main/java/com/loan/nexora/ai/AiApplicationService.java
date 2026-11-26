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

    @Transactional
    public AiRequirementResponse processRequirement(Long applicationId, AiRequirementRequest request) {
        List<QuestionDefinitionResponse> applicable = questionnaireService.getApplicableQuestions(applicationId);
        Set<String> validKeys = applicable.stream().map(QuestionDefinitionResponse::getQuestionKey)
                .collect(java.util.stream.Collectors.toSet());

        AiService.ExtractionResult extraction = aiService.extractRequirement(request.getMessage(), validKeys);

        Map<String, String> savedFields = new LinkedHashMap<>();

        // requestedAmount maps to LoanApplicationEntity.amountRequested, not a dynamic question.
        String requestedAmount = extraction.requirements().get("requestedAmount");
        if (requestedAmount != null) {
            try {
                UpdateLoanApplicationRequest amountUpdate = new UpdateLoanApplicationRequest();
                amountUpdate.setAmountRequested(new BigDecimal(requestedAmount));
                loanApplicationService.updateApplication(applicationId, amountUpdate);
                savedFields.put("requestedAmount", requestedAmount);
            } catch (Exception ignored) {
                // Don't let one bad AI-extracted value break the whole requirement capture.
            }
        }

        Map<String, String> answers = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : extraction.requirements().entrySet()) {
            if (!e.getKey().equals("requestedAmount")) {
                answers.put(e.getKey(), e.getValue());
            }
        }

        if (!answers.isEmpty()) {
            savedFields.putAll(submitBestEffort(applicationId, answers));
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
                .assistantMessage(extraction.assistantMessage())
                .aiAvailable(extraction.aiAvailable())
                .build();
    }

    /** Submits fields one at a time so one invalid value doesn't block the rest. */
    private Map<String, String> submitBestEffort(Long applicationId, Map<String, String> answers) {
        Map<String, String> accepted = new LinkedHashMap<>();
        try {
            SubmitQuestionnaireAnswersRequest req = new SubmitQuestionnaireAnswersRequest();
            req.setAnswers(answers);
            questionnaireService.submitAnswers(applicationId, req);
            accepted.putAll(answers);
            return accepted;
        } catch (BadRequestException wholeBatchFailed) {
            for (Map.Entry<String, String> e : answers.entrySet()) {
                try {
                    SubmitQuestionnaireAnswersRequest single = new SubmitQuestionnaireAnswersRequest();
                    single.setAnswers(Map.of(e.getKey(), e.getValue()));
                    questionnaireService.submitAnswers(applicationId, single);
                    accepted.put(e.getKey(), e.getValue());
                } catch (Exception ignored) {
                    // Skip values Groq got wrong/mistyped rather than failing the whole request.
                }
            }
            return accepted;
        }
    }

    public AiNextQuestionResponse getNextQuestion(Long applicationId) {
        List<QuestionDefinitionResponse> applicable = questionnaireService.getApplicableQuestions(applicationId);
        Optional<QuestionDefinitionResponse> next = applicable.stream()
                .filter(QuestionDefinitionResponse::isRequired)
                .filter(q -> q.getAnswerValue() == null)
                .min(Comparator.comparing(QuestionDefinitionResponse::getDisplayOrder));

        if (next.isEmpty()) {
            return AiNextQuestionResponse.builder().complete(true).build();
        }

        Map<String, String> known = applicable.stream()
                .filter(q -> q.getAnswerValue() != null)
                .collect(java.util.stream.Collectors.toMap(QuestionDefinitionResponse::getQuestionKey, QuestionDefinitionResponse::getAnswerValue));

        QuestionDefinitionResponse q = next.get();
        String phrased = aiService.phraseQuestion(q, known);
        boolean aiPhrased = !phrased.equals(q.getQuestionText());

        return AiNextQuestionResponse.builder()
                .complete(false)
                .questionKey(q.getQuestionKey())
                .questionText(phrased)
                .questionType(q.getQuestionType())
                .options(q.getOptions())
                .aiPhrased(aiPhrased)
                .build();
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
