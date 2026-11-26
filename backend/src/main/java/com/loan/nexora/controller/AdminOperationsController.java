package com.loan.nexora.controller;

import com.loan.nexora.dto.*;
import com.loan.nexora.entity.ApplicationStatus;
import com.loan.nexora.service.AdminAuditService;
import com.loan.nexora.service.AdminOperationsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/** ADMIN only (SecurityConfig: /api/admin/**). There is no public endpoint that creates ADMIN or OFFICER accounts. */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminOperationsController {

    private final AdminOperationsService service;
    private final AdminAuditService auditService;

    @GetMapping("/dashboard")
    public ResponseEntity<AdminDashboardResponse> dashboard() { return ResponseEntity.ok(service.dashboard()); }

    @GetMapping("/applications/search")
    public ResponseEntity<PageResponse<OfficerApplicationSummaryResponse>> search(
            @RequestParam(required = false) ApplicationStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long schemeId, @RequestParam(required = false) Long institutionId,
            @RequestParam(required = false) Long officerId, @RequestParam(required = false) String applicationNumber,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(service.searchApplications(status, from, to, schemeId, institutionId, officerId, applicationNumber, page, size));
    }

    @GetMapping("/applications/{id}/timeline")
    public ResponseEntity<List<ApplicationHistoryResponse>> timeline(@PathVariable Long id) { return ResponseEntity.ok(service.timeline(id)); }

    @GetMapping("/officers/{id}")
    public ResponseEntity<OfficerDetailResponse> officer(@PathVariable Long id) { return ResponseEntity.ok(service.officer(id)); }

    @GetMapping("/officers/details")
    public ResponseEntity<List<OfficerDetailResponse>> officerDetails() { return ResponseEntity.ok(service.officers()); }

    @PostMapping("/officers")
    public ResponseEntity<OfficerDetailResponse> createOfficer(@Valid @RequestBody CreateOfficerRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createOfficer(request));
    }

    @PostMapping("/officers/{id}/activate")
    public ResponseEntity<OfficerDetailResponse> activateOfficer(@PathVariable Long id) { return ResponseEntity.ok(service.setOfficerActive(id, true)); }

    @PostMapping("/officers/{id}/deactivate")
    public ResponseEntity<OfficerDetailResponse> deactivateOfficer(@PathVariable Long id) { return ResponseEntity.ok(service.setOfficerActive(id, false)); }

    @GetMapping("/institutions/{id}")
    public ResponseEntity<InstitutionDetailResponse> institution(@PathVariable Long id) { return ResponseEntity.ok(service.institution(id)); }

    @PostMapping("/institutions")
    public ResponseEntity<InstitutionDetailResponse> createInstitution(@Valid @RequestBody InstitutionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createInstitution(request));
    }

    @PutMapping("/institutions/{id}")
    public ResponseEntity<InstitutionDetailResponse> updateInstitution(@PathVariable Long id, @Valid @RequestBody InstitutionRequest request) {
        return ResponseEntity.ok(service.updateInstitution(id, request));
    }

    @PostMapping("/institutions/{id}/activate")
    public ResponseEntity<InstitutionDetailResponse> activateInstitution(@PathVariable Long id) { return ResponseEntity.ok(service.setInstitutionActive(id, true)); }

    @PostMapping("/institutions/{id}/deactivate")
    public ResponseEntity<InstitutionDetailResponse> deactivateInstitution(@PathVariable Long id) { return ResponseEntity.ok(service.setInstitutionActive(id, false)); }

    @GetMapping("/audit-logs")
    public ResponseEntity<PageResponse<AuditLogResponse>> auditLogs(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(auditService.list(page, size));
    }
}
