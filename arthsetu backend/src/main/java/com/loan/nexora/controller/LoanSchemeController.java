package com.loan.nexora.controller;

import com.loan.nexora.dto.LoanSchemeResponse;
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

    @GetMapping
    public ResponseEntity<List<LoanSchemeResponse>> getAllSchemes() {
        return ResponseEntity.ok(loanSchemeService.getAllActiveSchemes());
    }

    @GetMapping("/{id}")
    public ResponseEntity<LoanSchemeResponse> getSchemeById(@PathVariable Long id) {
        return ResponseEntity.ok(loanSchemeService.getSchemeById(id));
    }
}
