package com.loan.nexora.service;

import com.loan.nexora.entity.*;
import com.loan.nexora.exception.ForbiddenException;
import com.loan.nexora.exception.ResourceNotFoundException;
import com.loan.nexora.repository.LoanApplicationRepository;
import com.loan.nexora.repository.LoanOfficerRepository;
import com.loan.nexora.security.AuthenticatedUserProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Central officer authorization. ADMIN may access everything. An OFFICER may VIEW applications assigned
 * to them or still unassigned (claimable), and may ACT (verify documents, request info, approve, reject,
 * disburse) only on applications assigned to them. Anything else is 403.
 */
@Component
@RequiredArgsConstructor
public class OfficerAccessService {

    private final LoanApplicationRepository loanApplicationRepository;
    private final LoanOfficerRepository loanOfficerRepository;
    private final AuthenticatedUserProvider authenticatedUserProvider;

    public boolean isAdmin() {
        return authenticatedUserProvider.getCurrentUser().getRole() == Role.ADMIN;
    }

    /** The current user's active officer profile; null for admins. Throws 403 for anyone else. */
    public LoanOfficer currentOfficer() {
        User u = authenticatedUserProvider.getCurrentUser();
        if (u.getRole() == Role.ADMIN) return null;
        return loanOfficerRepository.findByUser(u).filter(LoanOfficer::isActive)
                .orElseThrow(() -> new ForbiddenException("Your account is not an active loan officer"));
    }

    public LoanApplicationEntity forView(Long applicationId) {
        LoanApplicationEntity a = find(applicationId);
        assertCanView(a);
        return a;
    }

    public LoanApplicationEntity forAction(Long applicationId) {
        // Pessimistic row lock: concurrent approve/reject/disburse on the same application are serialised.
        LoanApplicationEntity a = loanApplicationRepository.findByIdForUpdate(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found: " + applicationId));
        assertCanAct(a);
        return a;
    }

    public void assertCanView(LoanApplicationEntity a) {
        if (a.getStatus() == ApplicationStatus.DRAFT) throw new ResourceNotFoundException("Application not found: " + a.getId());
        LoanOfficer me = currentOfficer();
        if (me == null) return;
        if (a.getAssignedOfficer() != null && !a.getAssignedOfficer().getId().equals(me.getId())) {
            throw new ForbiddenException("This application is assigned to another officer");
        }
    }

    public void assertCanAct(LoanApplicationEntity a) {
        if (a.getStatus() == ApplicationStatus.DRAFT) throw new ResourceNotFoundException("Application not found: " + a.getId());
        LoanOfficer me = currentOfficer();
        if (me == null) return;
        if (a.getAssignedOfficer() == null || !a.getAssignedOfficer().getId().equals(me.getId())) {
            throw new ForbiddenException("This application is not assigned to you");
        }
    }

    private LoanApplicationEntity find(Long id) {
        return loanApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found: " + id));
    }
}
