package com.loan.nexora.controller;

import com.loan.nexora.ai.AiApplicationService;
import com.loan.nexora.dto.ai.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Phase 6: Groq-assisted natural-language requirement capture and
 * questionnaire guidance. Scoped under an application the authenticated
 * customer owns (enforced by the underlying services) — never a bare
 * global endpoint, so one customer can never feed AI data into another's
 * application. AI is an enhancement: every endpoint here still goes
 * through the existing, authoritative questionnaire/recommendation
 * services and degrades gracefully if Groq is unavailable.
 */
@RestController
@RequestMapping("/api/applications/{id}/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiApplicationService aiApplicationService;

    @PostMapping("/requirement")
    public ResponseEntity<AiRequirementResponse> submitRequirement(
            @PathVariable Long id, @Valid @RequestBody AiRequirementRequest request) {
        return ResponseEntity.ok(aiApplicationService.processRequirement(id, request));
    }

    @GetMapping("/next-question")
    public ResponseEntity<AiNextQuestionResponse> nextQuestion(@PathVariable Long id) {
        return ResponseEntity.ok(aiApplicationService.getNextQuestion(id));
    }

    @GetMapping("/recommendations/explained")
    public ResponseEntity<List<AiExplainedRecommendationResponse>> explainedRecommendations(@PathVariable Long id) {
        return ResponseEntity.ok(aiApplicationService.getExplainedRecommendations(id));
    }
}
