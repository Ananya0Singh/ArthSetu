package com.loan.nexora.service;

import com.loan.nexora.entity.LoanApplicationEntity;
import com.loan.nexora.entity.QuestionDefinition;
import com.loan.nexora.repository.QuestionDefinitionRepository;
import com.loan.nexora.repository.QuestionnaireAnswerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Resolves which questions currently apply to an application (common +
 * conditional-for-its-category) and whether all required ones are
 * answered. Kept as its own component, rather than folded into
 * QuestionnaireService, so both QuestionnaireService and
 * LoanApplicationService can depend on it without a circular bean
 * dependency (QuestionnaireService already depends on
 * LoanApplicationService for ownership checks).
 */
@Component
@RequiredArgsConstructor
class QuestionnaireCompletionChecker {

    private final QuestionDefinitionRepository questionDefinitionRepository;
    private final QuestionnaireAnswerRepository questionnaireAnswerRepository;

    List<QuestionDefinition> resolveApplicableQuestions(LoanApplicationEntity application) {
        List<QuestionDefinition> common = questionDefinitionRepository
                .findByActiveTrueAndCategoryIsNullOrderByDisplayOrderAsc();

        if (application.getCategory() == null) {
            return common;
        }

        List<QuestionDefinition> conditional = questionDefinitionRepository
                .findByActiveTrueAndCategoryOrderByDisplayOrderAsc(application.getCategory());

        List<QuestionDefinition> all = new ArrayList<>(common);
        all.addAll(conditional);
        return all;
    }

    boolean isComplete(LoanApplicationEntity application) {
        List<QuestionDefinition> applicable = resolveApplicableQuestions(application);

        Set<String> answeredKeys = questionnaireAnswerRepository.findByApplication(application).stream()
                .map(a -> a.getQuestionDefinition().getQuestionKey())
                .collect(Collectors.toSet());

        return applicable.stream()
                .filter(QuestionDefinition::isRequired)
                .allMatch(q -> answeredKeys.contains(q.getQuestionKey()));
    }
}
