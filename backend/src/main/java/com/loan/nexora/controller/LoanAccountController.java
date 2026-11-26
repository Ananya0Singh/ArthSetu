package com.loan.nexora.controller;

import com.loan.nexora.dto.*;
import com.loan.nexora.service.LoanAccountService;
import com.loan.nexora.service.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Customer dashboard, loan tracking (own loans only — enforced in the service) and notifications. PROTOTYPE: simulated payments. */
@RestController
@RequiredArgsConstructor
public class LoanAccountController {

    private final LoanAccountService loanAccountService;
    private final NotificationService notificationService;

    @GetMapping("/api/dashboard")
    public ResponseEntity<DashboardResponse> dashboard() { return ResponseEntity.ok(loanAccountService.dashboard()); }

    @GetMapping("/api/loans")
    public ResponseEntity<List<LoanAccountResponse>> myLoans() { return ResponseEntity.ok(loanAccountService.myLoans()); }

    @GetMapping("/api/loans/{loanAccountId}")
    public ResponseEntity<LoanAccountResponse> getLoan(@PathVariable Long loanAccountId) {
        return ResponseEntity.ok(loanAccountService.getMyLoan(loanAccountId));
    }

    @GetMapping("/api/loans/{loanAccountId}/schedule")
    public ResponseEntity<List<InstallmentResponse>> schedule(@PathVariable Long loanAccountId) {
        return ResponseEntity.ok(loanAccountService.getMySchedule(loanAccountId));
    }

    @GetMapping("/api/loans/{loanAccountId}/repayments")
    public ResponseEntity<List<RepaymentResponse>> repayments(@PathVariable Long loanAccountId) {
        return ResponseEntity.ok(loanAccountService.getMyRepayments(loanAccountId));
    }

    /** Records a SIMULATED payment. No real money moves. */
    @PostMapping("/api/loans/{loanAccountId}/repayments")
    public ResponseEntity<RepaymentResponse> recordRepayment(@PathVariable Long loanAccountId,
                                                             @Valid @RequestBody RecordRepaymentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(loanAccountService.recordRepayment(loanAccountId, request));
    }

    // ---- notifications ----
    @GetMapping("/api/applications/{applicationId}/loan-offer")
    public ResponseEntity<LoanOfferResponse> loanOffer(@PathVariable Long applicationId) {
        return ResponseEntity.ok(loanAccountService.getOffer(applicationId));
    }

    @PostMapping("/api/applications/{applicationId}/accept-loan")
    public ResponseEntity<LoanOfferResponse> acceptLoan(@PathVariable Long applicationId) {
        return ResponseEntity.ok(loanAccountService.acceptOffer(applicationId));
    }

    @GetMapping("/api/notifications")
    public ResponseEntity<List<NotificationResponse>> notifications(@RequestParam(defaultValue = "false") boolean unreadOnly) {
        return ResponseEntity.ok(notificationService.myNotifications(unreadOnly));
    }

    @GetMapping("/api/notifications/unread-count")
    public ResponseEntity<Map<String, Long>> unreadCount() {
        return ResponseEntity.ok(Map.of("unread", notificationService.unreadCount()));
    }

    @PostMapping("/api/notifications/{id}/read")
    public ResponseEntity<NotificationResponse> markRead(@PathVariable Long id) {
        return ResponseEntity.ok(notificationService.markRead(id));
    }

    @PostMapping("/api/notifications/read-all")
    public ResponseEntity<Map<String, Integer>> markAllRead() {
        return ResponseEntity.ok(Map.of("updated", notificationService.markAllRead()));
    }
}
