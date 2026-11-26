package com.loan.nexora.controller;

import com.loan.nexora.dto.CreateLoanApplicationRequest;
import com.loan.nexora.dto.LoanApplicationResponse;
import com.loan.nexora.dto.UpdateLoanApplicationRequest;
import com.loan.nexora.service.LoanApplicationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/applications")
@RequiredArgsConstructor
public class LoanApplicationController {

    private final LoanApplicationService loanApplicationService;

    @PostMapping
    public ResponseEntity<LoanApplicationResponse> createApplication(
            @Valid @RequestBody CreateLoanApplicationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(loanApplicationService.createApplication(request));
    }

    @GetMapping("/my")
    public ResponseEntity<List<LoanApplicationResponse>> getMyApplications() {
        return ResponseEntity.ok(loanApplicationService.getMyApplications());
    }

    @GetMapping("/{id}")
    public ResponseEntity<LoanApplicationResponse> getMyApplicationById(@PathVariable Long id) {
        return ResponseEntity.ok(loanApplicationService.getMyApplicationById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<LoanApplicationResponse> updateApplication(
            @PathVariable Long id, @Valid @RequestBody UpdateLoanApplicationRequest request) {
        return ResponseEntity.ok(loanApplicationService.updateApplication(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteApplication(@PathVariable Long id) {
        loanApplicationService.deleteApplication(id);
        return ResponseEntity.noContent().build();
    }

    // Scaffolding carried forward from Phase 1 — not part of the Phase 2
    // deliverables (submission comes later, after questionnaire → scheme
    // matching → document consent exist). Left compiling but unchanged.
    @PostMapping("/{id}/submit")
    public ResponseEntity<LoanApplicationResponse> submitApplication(@PathVariable Long id) {
        return ResponseEntity.ok(loanApplicationService.submitApplication(id));
    }

    @PostMapping("/{id}/resubmit-information")
    public ResponseEntity<LoanApplicationResponse> resubmitInformation(@PathVariable Long id) {
        return ResponseEntity.ok(loanApplicationService.resubmitInformation(id));
    }

    @GetMapping("/{id}/timeline")
    public ResponseEntity<List<com.loan.nexora.dto.TimelineEventResponse>> timeline(@PathVariable Long id) {
        return ResponseEntity.ok(loanApplicationService.getTimeline(id));
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<List<com.loan.nexora.dto.ApplicationHistoryResponse>> getHistory(@PathVariable Long id) {
        return ResponseEntity.ok(loanApplicationService.getHistory(id));
    }

    @GetMapping("/{id}/status")
    public ResponseEntity<com.loan.nexora.dto.ApplicationStatusResponse> getStatus(@PathVariable Long id) {
        return ResponseEntity.ok(loanApplicationService.getStatus(id));
    }
}
