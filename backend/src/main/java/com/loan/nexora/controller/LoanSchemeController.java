
package com.loan.nexora.controller;

import com.loan.nexora.dto.LoanSchemeResponse;
import com.loan.nexora.entity.SchemeType;
import com.loan.nexora.service.LoanSchemeService;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/schemes")
@RequiredArgsConstructor
public class LoanSchemeController {

    private final LoanSchemeService loanSchemeService;

    // Get all active schemes
    @GetMapping
    public ResponseEntity<List<LoanSchemeResponse>> getAllSchemes() {

        return ResponseEntity.ok(
                loanSchemeService.getAllActiveSchemes()
        );
    }

    // Get one active scheme by ID
    @GetMapping("/{id}")
    public ResponseEntity<LoanSchemeResponse> getSchemeById(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                loanSchemeService.getSchemeById(id)
        );
    }

    // Filter active schemes by category
    @GetMapping("/category/{schemeType}")
    public ResponseEntity<List<LoanSchemeResponse>> getSchemesByCategory(
            @PathVariable SchemeType schemeType) {

        return ResponseEntity.ok(
                loanSchemeService.getActiveSchemesByType(schemeType)
        );
    }
}
