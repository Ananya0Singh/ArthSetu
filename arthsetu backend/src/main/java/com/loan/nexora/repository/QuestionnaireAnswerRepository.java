package com.loan.nexora.repository;

import com.loan.nexora.entity.LoanApplicationEntity;
import com.loan.nexora.entity.QuestionDefinition;
import com.loan.nexora.entity.QuestionnaireAnswer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface QuestionnaireAnswerRepository extends JpaRepository<QuestionnaireAnswer, Long> {
    List<QuestionnaireAnswer> findByApplication(LoanApplicationEntity application);
    Optional<QuestionnaireAnswer> findByApplicationAndQuestionDefinition(
            LoanApplicationEntity application, QuestionDefinition questionDefinition);
}
