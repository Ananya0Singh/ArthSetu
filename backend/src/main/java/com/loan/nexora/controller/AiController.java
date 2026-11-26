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

    /** Phase 7: natural-language answer to a specific question ("About 6 lakh per year"). */
    @PostMapping("/answer")
    public ResponseEntity<AiAnswerResponse> submitAnswer(
            @PathVariable Long id, @Valid @RequestBody AiAnswerRequest request) {
        return ResponseEntity.ok(aiApplicationService.processAnswer(id, request));
    }

    /** Optional ?style= is a short sample of the user's own wording so the question can match their language. */
    @GetMapping("/next-question")
    public ResponseEntity<AiNextQuestionResponse> nextQuestion(
            @PathVariable Long id, @RequestParam(required = false) String style) {
        String sample = style == null ? null : (style.length() > 200 ? style.substring(0, 200) : style);
        return ResponseEntity.ok(aiApplicationService.getNextQuestion(id, sample));
    }

    @GetMapping("/recommendations/explained")
    public ResponseEntity<List<AiExplainedRecommendationResponse>> explainedRecommendations(@PathVariable Long id) {
        return ResponseEntity.ok(aiApplicationService.getExplainedRecommendations(id));
    }
}
