package com.loan.nexora.controller;

import com.loan.nexora.dto.*;
import com.loan.nexora.entity.ApplicationStatus;
import com.loan.nexora.service.OfficerApplicationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Access restricted to OFFICER/ADMIN — see SecurityConfig. */
@RestController
@RequestMapping("/api/officer/applications")
@RequiredArgsConstructor
public class OfficerApplicationController {

    private final OfficerApplicationService officerApplicationService;

    @GetMapping
    public ResponseEntity<List<OfficerApplicationSummaryResponse>> list(
            @RequestParam(required = false) ApplicationStatus status,
            @RequestParam(required = false) String applicationNumber,
            @RequestParam(required = false) Long schemeId) {
        return ResponseEntity.ok(officerApplicationService.listApplications(status, applicationNumber, schemeId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<OfficerApplicationResponse> getDetails(@PathVariable Long id) {
        return ResponseEntity.ok(officerApplicationService.getApplicationDetails(id));
    }

    @PostMapping("/{id}/review")
    public ResponseEntity<OfficerApplicationResponse> startReview(@PathVariable Long id) {
        return ResponseEntity.ok(officerApplicationService.startReview(id));
    }

    @PostMapping("/{id}/request-information")
    public ResponseEntity<OfficerApplicationResponse> requestInformation(
            @PathVariable Long id, @Valid @RequestBody AdditionalInformationRequest request) {
        return ResponseEntity.ok(officerApplicationService.requestAdditionalInformation(id, request));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<OfficerApplicationResponse> approve(
            @PathVariable Long id, @RequestBody(required = false) ApprovalRequest request) {
        return ResponseEntity.ok(officerApplicationService.approve(id, request != null ? request : new ApprovalRequest()));
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<OfficerApplicationResponse> reject(
            @PathVariable Long id, @Valid @RequestBody RejectionRequest request) {
        return ResponseEntity.ok(officerApplicationService.reject(id, request));
    }
}
