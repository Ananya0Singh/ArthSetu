package com.loan.nexora.controller;

import com.loan.nexora.dto.CalculatorRequest;
import com.loan.nexora.dto.CalculatorResponse;
import com.loan.nexora.dto.LoanSchemeResponse;
import com.loan.nexora.service.CalculatorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/applications/{id}")
@RequiredArgsConstructor
public class CalculatorController {

    private final CalculatorService calculatorService;

    /** Part 2: scheme terms to show before the calculator. */
    @GetMapping("/scheme-summary")
    public ResponseEntity<LoanSchemeResponse> getSchemeSummary(@PathVariable Long id) {
        return ResponseEntity.ok(calculatorService.getSelectedSchemeSummary(id));
    }

    @PostMapping("/calculator")
    public ResponseEntity<CalculatorResponse> calculate(
            @PathVariable Long id, @Valid @RequestBody CalculatorRequest request) {
        return ResponseEntity.ok(calculatorService.calculate(id, request));
    }

    /** Latest calculation for the currently selected scheme, or an empty/not-calculated shell if none yet. */
    @GetMapping("/calculator")
    public ResponseEntity<CalculatorResponse> getLatest(@PathVariable Long id) {
        return ResponseEntity.ok(calculatorService.getLatest(id));
    }
}
