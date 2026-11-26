package com.loan.nexora.service;

import com.loan.nexora.entity.LoanApplicationEntity;
import com.loan.nexora.entity.QuestionnaireAnswer;
import com.loan.nexora.entity.RequiredDocument;
import com.loan.nexora.repository.QuestionnaireAnswerRepository;
import com.loan.nexora.repository.RequiredDocumentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Single place that decides which RequiredDocument rows apply to an application: the scheme's
 * checklist, minus conditional documents whose questionnaire condition is not met (e.g.
 * CASTE_CERTIFICATE only when scStatus = true). Reuses the existing questionnaire answers.
 */
@Component
@RequiredArgsConstructor
public class RequiredDocumentResolver {

    private final RequiredDocumentRepository requiredDocumentRepository;
    private final QuestionnaireAnswerRepository questionnaireAnswerRepository;

    public List<RequiredDocument> resolve(LoanApplicationEntity application) {
        if (application.getLoanScheme() == null) return List.of();
        Map<String, String> answers = questionnaireAnswerRepository.findByApplication(application).stream()
                .collect(Collectors.toMap(a -> a.getQuestionDefinition().getQuestionKey(),
                        QuestionnaireAnswer::getAnswerValue, (a, b) -> b));
        return requiredDocumentRepository.findByLoanScheme(application.getLoanScheme()).stream()
                .filter(rd -> isApplicable(rd, answers))
                .toList();
    }

    static boolean isApplicable(RequiredDocument rd, Map<String, String> answers) {
        if (rd.getRequiredWhenAnswerKey() == null || rd.getRequiredWhenAnswerKey().isBlank()) return true;
        String actual = answers.get(rd.getRequiredWhenAnswerKey());
        return actual != null && actual.trim().equalsIgnoreCase(
                rd.getRequiredWhenAnswerValue() == null ? "" : rd.getRequiredWhenAnswerValue().trim());
    }
}
