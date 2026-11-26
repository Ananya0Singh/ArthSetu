package com.loan.nexora.controller;

import com.loan.nexora.dto.*;
import com.loan.nexora.entity.ApplicationStatus;
import com.loan.nexora.service.AdminWorkspaceService;
import com.loan.nexora.service.OfficerApplicationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** ADMIN only (SecurityConfig: /api/admin/**). */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminWorkspaceController {

    private final AdminWorkspaceService adminWorkspaceService;
    private final OfficerApplicationService officerApplicationService;

    @GetMapping("/applications")
    public ResponseEntity<List<OfficerApplicationSummaryResponse>> applications(
            @RequestParam(required = false) ApplicationStatus status,
            @RequestParam(required = false) String applicationNumber,
            @RequestParam(required = false) Long schemeId) {
        return ResponseEntity.ok(officerApplicationService.listApplications(status, applicationNumber, schemeId));
    }

    @GetMapping("/applications/{id}")
    public ResponseEntity<OfficerApplicationResponse> application(@PathVariable Long id) {
        return ResponseEntity.ok(officerApplicationService.getApplicationDetails(id));
    }

    @PostMapping("/applications/{id}/assign")
    public ResponseEntity<Map<String, String>> assign(@PathVariable Long id, @Valid @RequestBody AssignOfficerRequest request) {
        adminWorkspaceService.assign(id, request.getOfficerId());
        return ResponseEntity.ok(Map.of("message", "Application assigned"));
    }

    @GetMapping("/officers")
    public ResponseEntity<List<LoanOfficerResponse>> officers() { return ResponseEntity.ok(adminWorkspaceService.officers()); }

    @GetMapping("/institutions")
    public ResponseEntity<List<InstitutionResponse>> institutions() { return ResponseEntity.ok(adminWorkspaceService.institutions()); }

    @GetMapping("/activity")
    public ResponseEntity<List<AdminActivityResponse>> activity() { return ResponseEntity.ok(adminWorkspaceService.recentActivity()); }
}
