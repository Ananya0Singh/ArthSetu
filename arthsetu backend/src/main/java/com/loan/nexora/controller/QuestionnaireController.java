package com.loan.nexora.controller;

import com.loan.nexora.dto.QuestionDefinitionResponse;
import com.loan.nexora.dto.QuestionnaireStateResponse;
import com.loan.nexora.dto.SubmitQuestionnaireAnswersRequest;
import com.loan.nexora.service.QuestionnaireService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/applications/{id}")
@RequiredArgsConstructor
public class QuestionnaireController {

    private final QuestionnaireService questionnaireService;

    /** Common questions always included; conditional ones added once the application's category is set. */
    @GetMapping("/questions")
    public ResponseEntity<List<QuestionDefinitionResponse>> getQuestions(@PathVariable Long id) {
        return ResponseEntity.ok(questionnaireService.getApplicableQuestions(id));
    }

    @PutMapping("/questionnaire")
    public ResponseEntity<QuestionnaireStateResponse> submitAnswers(
            @PathVariable Long id, @Valid @RequestBody SubmitQuestionnaireAnswersRequest request) {
        return ResponseEntity.ok(questionnaireService.submitAnswers(id, request));
    }
}
