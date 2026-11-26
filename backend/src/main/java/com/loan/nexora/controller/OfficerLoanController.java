package com.loan.nexora.controller;

import com.loan.nexora.dto.*;
import com.loan.nexora.entity.LoanAccountStatus;
import com.loan.nexora.service.LoanAccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** OFFICER/ADMIN only (see SecurityConfig). Read-only view of loan accounts + the simulated disbursement action. */
@RestController
@RequiredArgsConstructor
public class OfficerLoanController {

    private final LoanAccountService loanAccountService;

    /** PROTOTYPE: records a simulated disbursement and creates the loan account. No real money transfer. */
    @PostMapping("/api/officer/applications/{applicationId}/disburse")
    public ResponseEntity<LoanAccountResponse> disburse(@PathVariable Long applicationId,
                                                        @Valid @RequestBody(required = false) DisburseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(loanAccountService.disburse(applicationId, request));
    }

    @GetMapping("/api/officer/loans")
    public ResponseEntity<List<LoanAccountResponse>> list(@RequestParam(required = false) LoanAccountStatus status) {
        return ResponseEntity.ok(loanAccountService.listForOfficer(status));
    }

    @GetMapping("/api/officer/loans/{loanAccountId}")
    public ResponseEntity<LoanAccountResponse> get(@PathVariable Long loanAccountId) {
        return ResponseEntity.ok(loanAccountService.getForOfficer(loanAccountId));
    }

    @GetMapping("/api/officer/loans/{loanAccountId}/schedule")
    public ResponseEntity<List<InstallmentResponse>> schedule(@PathVariable Long loanAccountId) {
        return ResponseEntity.ok(loanAccountService.scheduleForOfficer(loanAccountId));
    }

    @GetMapping("/api/officer/loans/{loanAccountId}/repayments")
    public ResponseEntity<List<RepaymentResponse>> repayments(@PathVariable Long loanAccountId) {
        return ResponseEntity.ok(loanAccountService.repaymentsForOfficer(loanAccountId));
    }
}
