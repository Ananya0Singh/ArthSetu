package com.loan.nexora.service;

import com.loan.nexora.dto.QuestionDefinitionResponse;
import com.loan.nexora.dto.QuestionnaireStateResponse;
import com.loan.nexora.dto.SubmitQuestionnaireAnswersRequest;
import com.loan.nexora.entity.*;
import com.loan.nexora.exception.BadRequestException;
import com.loan.nexora.repository.QuestionDefinitionRepository;
import com.loan.nexora.repository.QuestionnaireAnswerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Manages ArthSetu's dynamic, data-driven questionnaire: which questions
 * currently apply to an application (common + conditional-for-its-
 * category), and the applicant's answers to them. Adding a new question
 * — even for a brand-new scheme category — is a QuestionDefinition row
 * (see data.sql), never a code change here.
 */
@Service
@RequiredArgsConstructor
public class QuestionnaireService {

    /**
     * Reserved key for the one question that drives routing: which
     * category (e.g. "EDUCATION", "MICRO_FINANCE", "TERM_LOAN") the
     * application belongs to. Answering it also sets
     * LoanApplicationEntity.category (see submitAnswers below) so the
     * rest of the system — conditional-question resolution and
     * SchemeRecommendationService's category gate — can read it directly
     * without re-parsing answers.
     */
    public static final String CATEGORY_QUESTION_KEY = "purposeCategory";

    private final LoanApplicationService loanApplicationService;
    private final QuestionDefinitionRepository questionDefinitionRepository;
    private final QuestionnaireAnswerRepository questionnaireAnswerRepository;
    private final QuestionnaireCompletionChecker completionChecker;
    private final ApplicationHistoryService applicationHistoryService;

    public List<QuestionDefinitionResponse> getApplicableQuestions(Long applicationId) {
        LoanApplicationEntity application = loanApplicationService.findOwnedOrThrow(applicationId);
        return buildQuestionResponses(application);
    }

    /** Phase 7: current category of an application the caller owns (null if not yet chosen). */
    public String getApplicationCategory(Long applicationId) {
        return loanApplicationService.findOwnedOrThrow(applicationId).getCategory();
    }

    /** Phase 7: ownership + DRAFT check used by the AI flow before any write. */
    public void assertEditable(Long applicationId) {
        LoanApplicationEntity application = loanApplicationService.findOwnedOrThrow(applicationId);
        if (application.getStatus() != ApplicationStatus.DRAFT) {
            throw new BadRequestException("The questionnaire can only be edited while the application is in DRAFT status");
        }
    }

    /** Phase 7: authoritative completion check (delegates to the existing checker). */
    public boolean isQuestionnaireComplete(Long applicationId) {
        return completionChecker.isComplete(loanApplicationService.findOwnedOrThrow(applicationId));
    }

    /** Phase 7: every active question key across all categories (for AI extraction hints only). */
    public Set<String> getAllActiveQuestionKeys() {
        return questionDefinitionRepository.findAll().stream()
                .filter(QuestionDefinition::isActive)
                .map(QuestionDefinition::getQuestionKey)
                .collect(Collectors.toCollection(java.util.LinkedHashSet::new));
    }

    /**
     * Saves answers one at a time; invalid values are skipped and reported
     * rather than failing the whole batch. Validation is the existing
     * submitAnswers validation — nothing is bypassed.
     */
    public Map<String, String> submitBestEffort(Long applicationId, Map<String, String> answers, Map<String, String> rejected) {
        Map<String, String> accepted = new java.util.LinkedHashMap<>();
        for (Map.Entry<String, String> e : answers.entrySet()) {
            try {
                SubmitQuestionnaireAnswersRequest single = new SubmitQuestionnaireAnswersRequest();
                single.setAnswers(Map.of(e.getKey(), e.getValue()));
                submitAnswers(applicationId, single);
                accepted.put(e.getKey(), e.getValue());
            } catch (BadRequestException ex) {
                if (rejected != null) rejected.put(e.getKey(), ex.getMessage());
            }
        }
        return accepted;
    }

    /**
     * Saves whatever answers are provided. Partial submissions are
     * allowed and expected — e.g. the applicant answers the common
     * questions (including "purposeCategory") first, fetches the
     * newly-unlocked conditional questions, then submits those in a
     * later call. Existing answers not present in this request are left
     * untouched.
     */
    @Transactional
    public QuestionnaireStateResponse submitAnswers(Long applicationId, SubmitQuestionnaireAnswersRequest request) {
        LoanApplicationEntity application = loanApplicationService.findOwnedOrThrow(applicationId);

        if (application.getStatus() != ApplicationStatus.DRAFT) {
            throw new BadRequestException("The questionnaire can only be edited while the application is in DRAFT status");
        }

        Map<String, String> incoming = request.getAnswers();

        // Process the category selector first (if included in this
        // request) so its conditional questions become resolvable/
        // answerable within this same call.
        if (incoming.containsKey(CATEGORY_QUESTION_KEY)) {
            QuestionDefinition categoryQuestion = questionDefinitionRepository
                    .findByQuestionKeyAndCategoryIsNull(CATEGORY_QUESTION_KEY)
                    .orElseThrow(() -> new IllegalStateException(
                            "Category question is not configured: " + CATEGORY_QUESTION_KEY));
            String categoryValue = incoming.get(CATEGORY_QUESTION_KEY);
            validateAnswerValue(categoryQuestion, categoryValue);

            String previousCategory = application.getCategory();
            boolean categoryChanged = previousCategory != null && !previousCategory.equals(categoryValue);

            loanApplicationService.setApplicationCategory(application, categoryValue);
            upsertAnswer(application, categoryQuestion, categoryValue);

            if (categoryChanged) {
                // Old conditional answers (e.g. MICRO_FINANCE business
                // questions) must not silently influence an EDUCATION
                // recommendation. Common answers are untouched.
                List<QuestionnaireAnswer> stale = questionnaireAnswerRepository.findByApplication(application).stream()
                        .filter(a -> a.getQuestionDefinition().getCategory() != null
                                && !a.getQuestionDefinition().getCategory().equals(categoryValue))
                        .toList();
                questionnaireAnswerRepository.deleteAll(stale);

                // A scheme selected under the old category is no longer
                // meaningful — never leave a stale selection in place.
                if (application.getLoanScheme() != null) {
                    loanApplicationService.clearSelectedScheme(application);
                }
            }
        }

        Map<String, QuestionDefinition> applicableByKey = completionChecker.resolveApplicableQuestions(application)
                .stream()
                .collect(Collectors.toMap(QuestionDefinition::getQuestionKey, q -> q, (a, b) -> b));

        for (Map.Entry<String, String> entry : incoming.entrySet()) {
            if (entry.getKey().equals(CATEGORY_QUESTION_KEY)) {
                continue; // already handled above
            }
            QuestionDefinition question = applicableByKey.get(entry.getKey());
            if (question == null) {
                throw new BadRequestException("Question is not applicable to this application: " + entry.getKey());
            }
            validateAnswerValue(question, entry.getValue());
            upsertAnswer(application, question, entry.getValue());
        }

        boolean complete = completionChecker.isComplete(application);
        if (complete) {
            applicationHistoryService.recordOnce(application, "QUESTIONNAIRE_COMPLETED", "Questionnaire completed", application.getUser());
        }
        return QuestionnaireStateResponse.builder()
                .complete(complete)
                .questions(buildQuestionResponses(application))
                .build();
    }

    private List<QuestionDefinitionResponse> buildQuestionResponses(LoanApplicationEntity application) {
        Map<String, String> answers = questionnaireAnswerRepository.findByApplication(application).stream()
                .collect(Collectors.toMap(a -> a.getQuestionDefinition().getQuestionKey(),
                        QuestionnaireAnswer::getAnswerValue, (a, b) -> b));

        return completionChecker.resolveApplicableQuestions(application).stream()
                .map(q -> QuestionDefinitionResponse.builder()
                        .id(q.getId())
                        .questionKey(q.getQuestionKey())
                        .questionText(q.getQuestionText())
                        .questionType(q.getQuestionType())
                        .required(q.isRequired())
                        .displayOrder(q.getDisplayOrder())
                        .category(q.getCategory())
                        .options(q.getOptions())
                        .answerValue(answers.get(q.getQuestionKey()))
                        .build())
                .toList();
    }

    private void upsertAnswer(LoanApplicationEntity application, QuestionDefinition question, String value) {
        QuestionnaireAnswer answer = questionnaireAnswerRepository
                .findByApplicationAndQuestionDefinition(application, question)
                .orElse(QuestionnaireAnswer.builder().application(application).questionDefinition(question).build());
        answer.setAnswerValue(value);
        questionnaireAnswerRepository.save(answer);
    }

    /**
     * Type/option validation per QuestionDefinition.questionType. Blank
     * values are accepted only for non-required questions. This is
     * per-answer validation, not the "is the whole questionnaire
     * complete" check (see QuestionnaireCompletionChecker) — required-
     * ness here just means "if you're answering it, answer it properly".
     */
    private void validateAnswerValue(QuestionDefinition question, String value) {
        if (value == null || value.isBlank()) {
            if (question.isRequired()) {
                throw new BadRequestException("A value is required for: " + question.getQuestionKey());
            }
            return;
        }

        String trimmed = value.trim();
        switch (question.getQuestionType()) {
            case NUMBER -> {
                try {
                    Long.parseLong(trimmed);
                } catch (NumberFormatException e) {
                    throw new BadRequestException("Expected a whole number for: " + question.getQuestionKey());
                }
            }
            case DECIMAL -> {
                try {
                    new BigDecimal(trimmed);
                } catch (NumberFormatException e) {
                    throw new BadRequestException("Expected a decimal number for: " + question.getQuestionKey());
                }
            }
            case BOOLEAN -> {
                if (!trimmed.equalsIgnoreCase("true") && !trimmed.equalsIgnoreCase("false")) {
                    throw new BadRequestException("Expected true/false for: " + question.getQuestionKey());
                }
            }
            case DATE -> {
                try {
                    LocalDate.parse(trimmed);
                } catch (DateTimeParseException e) {
                    throw new BadRequestException("Expected a date (YYYY-MM-DD) for: " + question.getQuestionKey());
                }
            }
            case SELECT -> {
                if (!question.getOptions().contains(trimmed)) {
                    throw new BadRequestException("Invalid option for " + question.getQuestionKey() + ": " + trimmed);
                }
            }
            case MULTI_SELECT -> {
                List<String> chosen = Arrays.stream(trimmed.split(","))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .toList();
                if (chosen.isEmpty() || !question.getOptions().containsAll(chosen)) {
                    throw new BadRequestException("Invalid option(s) for " + question.getQuestionKey() + ": " + trimmed);
                }
            }
            case TEXT -> {
                // Any non-blank string is accepted.
            }
        }
    }
}
