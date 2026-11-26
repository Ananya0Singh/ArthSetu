package com.loan.nexora.service;

import com.loan.nexora.dto.*;
import com.loan.nexora.entity.*;
import com.loan.nexora.exception.BadRequestException;
import com.loan.nexora.exception.ResourceNotFoundException;
import com.loan.nexora.repository.*;
import com.loan.nexora.security.AuthenticatedUserProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** ADMIN-only workspace: officers, institutions, (re)assignment and recent approval activity. */
@Service
@RequiredArgsConstructor
public class AdminWorkspaceService {

    private static final Set<ApplicationStatus> ASSIGNABLE =
            EnumSet.of(ApplicationStatus.SUBMITTED, ApplicationStatus.UNDER_REVIEW, ApplicationStatus.ADDITIONAL_INFORMATION_REQUIRED);

    private final LoanOfficerRepository loanOfficerRepository;
    private final InstitutionRepository institutionRepository;
    private final LoanApplicationRepository loanApplicationRepository;
    private final ApplicationHistoryRepository applicationHistoryRepository;
    private final ApplicationHistoryService applicationHistoryService;
    private final NotificationService notificationService;
    private final AuthenticatedUserProvider authenticatedUserProvider;
    private final AdminAuditService auditService;

    @Transactional(readOnly = true)
    public List<LoanOfficerResponse> officers() {
        return loanOfficerRepository.findAll().stream().map(o -> LoanOfficerResponse.builder().id(o.getId())
                .fullName(o.getUser().getFullName()).employeeId(o.getEmployeeId()).designation(o.getDesignation())
                .institution(toInstitution(o.getInstitution())).build()).toList();
    }

    @Transactional(readOnly = true)
    public List<InstitutionResponse> institutions() {
        return institutionRepository.findAll().stream().map(AdminWorkspaceService::toInstitution).toList();
    }

    /** Assigns or reassigns an application to an active officer. Records history and notifies the customer. */
    @Transactional
    public void assign(Long applicationId, Long officerId) {
        LoanApplicationEntity app = loanApplicationRepository.findByIdForUpdate(applicationId) // row lock: no concurrent assign/decision
                .orElseThrow(() -> new ResourceNotFoundException("Application not found: " + applicationId));
        if (!ASSIGNABLE.contains(app.getStatus())) {
            throw new BadRequestException("An application in status " + app.getStatus() + " cannot be (re)assigned");
        }
        LoanOfficer officer = loanOfficerRepository.findById(officerId)
                .orElseThrow(() -> new ResourceNotFoundException("Officer not found: " + officerId));
        if (!officer.isActive()) throw new BadRequestException("The selected officer is not active");
        boolean reassign = app.getAssignedOfficer() != null;
        if (reassign && app.getAssignedOfficer().getId().equals(officer.getId())) {
            throw new BadRequestException("The application is already assigned to this officer");
        }
        app.setAssignedOfficer(officer);
        app.setAssignedAt(java.time.LocalDateTime.now());
        loanApplicationRepository.save(app);
        applicationHistoryService.record(app, reassign ? "APPLICATION_REASSIGNED" : "APPLICATION_ASSIGNED",
                app.getStatus(), app.getStatus(), "Admin assigned the application to officer " + officer.getEmployeeId(),
                authenticatedUserProvider.getCurrentUser());
        auditService.log(reassign ? "APPLICATION_REASSIGNED" : "APPLICATION_ASSIGNED", "APPLICATION", app.getId(),
                "Assigned to officer " + officer.getEmployeeId());
        notificationService.notify(app.getUser(), NotificationType.APPLICATION_UPDATE, "Officer assigned",
                "A loan officer has been assigned to your application " + app.getApplicationNumber() + ".");
    }

    @Transactional(readOnly = true)
    public List<AdminActivityResponse> recentActivity() {
        return applicationHistoryRepository.findTop50ByOrderByCreatedAtDesc().stream()
                .map(h -> AdminActivityResponse.builder().applicationId(h.getApplication().getId())
                        .applicationNumber(h.getApplication().getApplicationNumber()).eventType(h.getEventType())
                        .newStatus(h.getNewStatus()).description(h.getDescription())
                        .performedByName(h.getPerformedBy() != null ? h.getPerformedBy().getFullName() : null)
                        .at(h.getCreatedAt()).build()).toList();
    }

    static InstitutionResponse toInstitution(Institution i) {
        return InstitutionResponse.builder().id(i.getId()).name(i.getName()).institutionType(i.getInstitutionType())
                .city(i.getCity()).state(i.getState()).active(i.isActive()).build();
    }
}
