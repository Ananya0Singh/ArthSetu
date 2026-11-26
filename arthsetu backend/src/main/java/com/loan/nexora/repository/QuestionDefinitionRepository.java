package com.loan.nexora.repository;

import com.loan.nexora.entity.QuestionDefinition;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface QuestionDefinitionRepository extends JpaRepository<QuestionDefinition, Long> {
    List<QuestionDefinition> findByActiveTrueAndCategoryIsNullOrderByDisplayOrderAsc();
    List<QuestionDefinition> findByActiveTrueAndCategoryOrderByDisplayOrderAsc(String category);
    Optional<QuestionDefinition> findByQuestionKeyAndCategoryIsNull(String questionKey);
}
