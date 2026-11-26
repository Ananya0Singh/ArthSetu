package com.loan.nexora.controller;

import com.loan.nexora.dto.LoanApplicationResponse;
import com.loan.nexora.dto.SchemeRecommendationResponse;
import com.loan.nexora.dto.SelectRecommendationRequest;
import com.loan.nexora.service.SchemeRecommendationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/applications/{id}")
@RequiredArgsConstructor
public class RecommendationController {

    private final SchemeRecommendationService schemeRecommendationService;

    @GetMapping("/recommendations")
    public ResponseEntity<List<SchemeRecommendationResponse>> getRecommendations(@PathVariable Long id) {
        return ResponseEntity.ok(schemeRecommendationService.getRecommendations(id));
    }

    @PostMapping("/recommendation/select")
    public ResponseEntity<LoanApplicationResponse> selectRecommendation(
            @PathVariable Long id, @Valid @RequestBody SelectRecommendationRequest request) {
        return ResponseEntity.ok(schemeRecommendationService.selectRecommendation(id, request));
    }
}
