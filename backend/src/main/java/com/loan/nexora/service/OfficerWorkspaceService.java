package com.loan.nexora.service;

import com.loan.nexora.dto.*;
import com.loan.nexora.entity.*;
import com.loan.nexora.exception.BadRequestException;
import com.loan.nexora.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/** OFFICER workspace: identity always comes from the security context, never from a request parameter. */
@Service
@RequiredArgsConstructor
public class OfficerWorkspaceService {

    private final OfficerAccessService officerAccessService;
    private final LoanApplicationRepository loanApplicationRepository;
    private final LoanAccountRepository loanAccountRepository;
    private final DocumentVerificationRepository documentVerificationRepository;
    private final ApplicationHistoryRepository applicationHistoryRepository;

    private LoanOfficer me() {
        LoanOfficer o = officerAccessService.currentOfficer();
        if (o == null) throw new BadRequestException("This endpoint is for loan officers; admins have no officer profile");
        return o;
    }

    @Transactional(readOnly = true)
    public OfficerProfileResponse profile() {
        LoanOfficer o = me();
        return OfficerProfileResponse.builder().officerId(o.getId()).fullName(o.getUser().getFullName())
                .email(o.getUser().getEmail()).employeeId(o.getEmployeeId()).designation(o.getDesignation())
                .active(o.isActive()).institution(AdminWorkspaceService.toInstitution(o.getInstitution())).build();
    }

    @Transactional(readOnly = true)
    public OfficerDashboardResponse dashboard() {
        LoanOfficer o = me();
        long awaiting = disbursable(o).size();
        return OfficerDashboardResponse.builder()
                .assignedApplications(loanApplicationRepository.countByAssignedOfficer(o))
                .unassignedClaimable(loanApplicationRepository.countByAssignedOfficerIsNullAndStatus(ApplicationStatus.SUBMITTED))
                .underReview(loanApplicationRepository.countByAssignedOfficerAndStatus(o, ApplicationStatus.UNDER_REVIEW))
                .additionalInformationRequired(loanApplicationRepository.countByAssignedOfficerAndStatus(o, ApplicationStatus.ADDITIONAL_INFORMATION_REQUIRED))
                .approved(loanApplicationRepository.countByAssignedOfficerAndStatus(o, ApplicationStatus.APPROVED))
                .rejected(loanApplicationRepository.countByAssignedOfficerAndStatus(o, ApplicationStatus.REJECTED))
                .awaitingDisbursement(awaiting)
                .disbursed(loanAccountRepository.countByLoanApplication_AssignedOfficer(o))
                .pendingDocumentVerifications(documentVerificationRepository.countPendingForOfficer(o.getId(), AdminOperationsService.AWAITING_OFFICER))
                .build();
    }

    /** Applications assigned to the calling officer, with status/date filters, paginated. */
    @Transactional(readOnly = true)
    public PageResponse<OfficerApplicationSummaryResponse> myApplications(ApplicationStatus status, LocalDate from, LocalDate to, int page, int size) {
        LoanOfficer o = me();
        if (from != null && to != null && from.isAfter(to)) throw new BadRequestException("'from' date cannot be after 'to' date");
        Specification<LoanApplicationEntity> spec = (r, q, cb) -> cb.equal(r.get("assignedOfficer").get("id"), o.getId());
        spec = spec.and((r, q, cb) -> cb.notEqual(r.get("status"), ApplicationStatus.DRAFT));
        if (status != null) spec = spec.and((r, q, cb) -> cb.equal(r.get("status"), status));
        if (from != null) spec = spec.and((r, q, cb) -> cb.greaterThanOrEqualTo(r.get("createdAt"), from.atStartOfDay()));
        if (to != null) spec = spec.and((r, q, cb) -> cb.lessThan(r.get("createdAt"), to.plusDays(1).atStartOfDay()));
        var result = loanApplicationRepository.findAll(spec,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "createdAt")));
        return PageResponse.of(result.map(OfficerWorkspaceService::summary));
    }

    /** Review history of an application the officer may view (assigned to them or unassigned). */
    @Transactional(readOnly = true)
    public List<ApplicationHistoryResponse> reviewHistory(Long applicationId) {
        LoanApplicationEntity a = officerAccessService.forView(applicationId);
        return AdminOperationsService.toHistory(a, applicationHistoryRepository);
    }

    /** APPROVED + customer-accepted + assigned to me + no loan account yet. Approval is not disbursement. */
    @Transactional(readOnly = true)
    public List<OfficerApplicationSummaryResponse> disbursementEligible() {
        return disbursable(me()).stream().map(OfficerWorkspaceService::summary).toList();
    }

    private List<LoanApplicationEntity> disbursable(LoanOfficer o) {
        Specification<LoanApplicationEntity> spec = (r, q, cb) -> cb.and(
                cb.equal(r.get("assignedOfficer").get("id"), o.getId()),
                cb.equal(r.get("status"), ApplicationStatus.APPROVED),
                cb.isNotNull(r.get("loanAcceptedAt")),
                cb.isNotNull(r.get("approvedAmount")));
        return loanApplicationRepository.findAll(spec, Sort.by(Sort.Direction.DESC, "createdAt")).stream()
                .filter(a -> !loanAccountRepository.existsByLoanApplication(a)).toList();
    }

    static OfficerApplicationSummaryResponse summary(LoanApplicationEntity a) {
        return OfficerApplicationSummaryResponse.builder().id(a.getId()).applicationNumber(a.getApplicationNumber())
                .applicantName(a.getUser().getFullName()).amountRequested(a.getAmountRequested())
                .schemeName(a.getLoanScheme() != null ? a.getLoanScheme().getSchemeName() : null).status(a.getStatus())
                .assignedOfficerName(a.getAssignedOfficer() != null ? a.getAssignedOfficer().getUser().getFullName() : null)
                .createdAt(a.getCreatedAt()).build();
    }
}
