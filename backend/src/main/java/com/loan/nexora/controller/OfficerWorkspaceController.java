package com.loan.nexora.controller;

import com.loan.nexora.dto.*;
import com.loan.nexora.entity.ApplicationStatus;
import com.loan.nexora.service.OfficerWorkspaceService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/** OFFICER (or ADMIN, which gets 400 since it has no officer profile) — SecurityConfig: /api/officer/**. */
@RestController
@RequestMapping("/api/officer")
@RequiredArgsConstructor
public class OfficerWorkspaceController {

    private final OfficerWorkspaceService service;

    @GetMapping("/profile")
    public ResponseEntity<OfficerProfileResponse> profile() { return ResponseEntity.ok(service.profile()); }

    @GetMapping("/dashboard")
    public ResponseEntity<OfficerDashboardResponse> dashboard() { return ResponseEntity.ok(service.dashboard()); }

    @GetMapping("/my-applications")
    public ResponseEntity<PageResponse<OfficerApplicationSummaryResponse>> myApplications(
            @RequestParam(required = false) ApplicationStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(service.myApplications(status, from, to, page, size));
    }

    @GetMapping("/applications/{id}/history")
    public ResponseEntity<List<ApplicationHistoryResponse>> history(@PathVariable Long id) {
        return ResponseEntity.ok(service.reviewHistory(id));
    }

    @GetMapping("/disbursements/eligible")
    public ResponseEntity<List<OfficerApplicationSummaryResponse>> eligible() { return ResponseEntity.ok(service.disbursementEligible()); }
}
