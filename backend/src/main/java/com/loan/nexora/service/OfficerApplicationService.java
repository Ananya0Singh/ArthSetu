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

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Officer-side application review workflow. Status changes always go through ApplicationHistoryService. */
@Service
@RequiredArgsConstructor
public class OfficerApplicationService {

    private final LoanApplicationRepository loanApplicationRepository;
    private final LoanOfficerRepository loanOfficerRepository;
    private final ApplicationHistoryService applicationHistoryService;
    private final ApplicationHistoryRepository applicationHistoryRepository;
    private final QuestionnaireAnswerRepository questionnaireAnswerRepository;
    private final DocumentRepository documentRepository;
    private final com.loan.nexora.repository.DocumentVerificationRepository documentVerificationRepository;
    private final LoanCalculationRepository loanCalculationRepository;
    private final AuthenticatedUserProvider authenticatedUserProvider;
    private final NotificationService notificationService;
    private final OfficerAccessService officerAccessService;
    private final ApplicationDocumentGate applicationDocumentGate;

    @Transactional(readOnly = true)
    public List<OfficerApplicationSummaryResponse> listApplications(ApplicationStatus status, String applicationNumber, Long schemeId) {
        // ADMIN: everything submitted. OFFICER: only own assignments + unassigned (claimable) applications.
        LoanOfficer me = officerAccessService.currentOfficer();
        List<LoanApplicationEntity> visible = me == null
                ? loanApplicationRepository.findAllSubmitted()
                : loanApplicationRepository.findVisibleToOfficer(me.getId());
        return visible.stream()
                .filter(a -> status == null || a.getStatus() == status)
                .filter(a -> applicationNumber == null || applicationNumber.equalsIgnoreCase(a.getApplicationNumber()))
                .filter(a -> schemeId == null || (a.getLoanScheme() != null && schemeId.equals(a.getLoanScheme().getId())))
                .map(a -> OfficerApplicationSummaryResponse.builder()
                        .id(a.getId())
                        .applicationNumber(a.getApplicationNumber())
                        .applicantName(a.getUser().getFullName())
                        .amountRequested(a.getAmountRequested())
                        .schemeName(a.getLoanScheme() != null ? a.getLoanScheme().getSchemeName() : null)
                        .status(a.getStatus())
                        .assignedOfficerName(a.getAssignedOfficer() != null ? a.getAssignedOfficer().getUser().getFullName() : null)
                        .createdAt(a.getCreatedAt())
                        .build())
                .toList();
    }

    @Transactional(readOnly = true)
    public OfficerApplicationResponse getApplicationDetails(Long applicationId) {
        return toDetailResponse(officerAccessService.forView(applicationId));
    }

    @Transactional
    public OfficerApplicationResponse startReview(Long applicationId) {
        LoanApplicationEntity application = officerAccessService.forView(applicationId); // 403 if assigned to someone else
        User officerUser = authenticatedUserProvider.getCurrentUser();

        if (application.getAssignedOfficer() == null) {
            LoanOfficer officer = officerAccessService.currentOfficer();
            if (officer == null) throw new BadRequestException("Admins cannot claim an application; an officer must start the review");
            application.setAssignedOfficer(officer);
            application.setAssignedAt(java.time.LocalDateTime.now());
            applicationHistoryService.record(application, "APPLICATION_ASSIGNED", null, null,
                    "Assigned to officer " + officer.getEmployeeId(), officerUser);
            notificationService.notify(application.getUser(), NotificationType.APPLICATION_UPDATE, "Officer assigned",
                    "A loan officer has been assigned to your application " + application.getApplicationNumber() + ".");
        }

        applicationHistoryService.transition(application, ApplicationStatus.UNDER_REVIEW,
                "REVIEW_STARTED", "Officer started reviewing the application", officerUser);
        notificationService.notify(application.getUser(), NotificationType.APPLICATION_UPDATE, "Application under review",
                "Your loan application " + application.getApplicationNumber() + " is now under review.");
        return toDetailResponse(loanApplicationRepository.save(application));
    }

    @Transactional
    public OfficerApplicationResponse requestAdditionalInformation(Long applicationId, AdditionalInformationRequest request) {
        LoanApplicationEntity application = officerAccessService.forAction(applicationId);
        User officerUser = authenticatedUserProvider.getCurrentUser();
        applicationHistoryService.transition(application, ApplicationStatus.ADDITIONAL_INFORMATION_REQUIRED,
                "ADDITIONAL_INFORMATION_REQUESTED", request.getComment(), officerUser);
        notificationService.notify(application.getUser(), NotificationType.APPLICATION_UPDATE, "Additional information required",
                "Additional documents or information are required for application " + application.getApplicationNumber() + ".");
        return toDetailResponse(loanApplicationRepository.save(application));
    }

    @Transactional
    public OfficerApplicationResponse approve(Long applicationId, ApprovalRequest request) {
        LoanApplicationEntity application = officerAccessService.forAction(applicationId);
        User officerUser = authenticatedUserProvider.getCurrentUser();
        if (application.getStatus() != ApplicationStatus.UNDER_REVIEW) {
            throw new BadRequestException("Cannot move application from " + application.getStatus() + " to APPROVED");
        }
        java.math.BigDecimal requested = application.getAmountRequested();
        java.math.BigDecimal approved = request.getApprovedAmount() != null ? request.getApprovedAmount() : requested;
        if (approved.signum() <= 0) throw new BadRequestException("Approved amount must be greater than zero");
        if (approved.stripTrailingZeros().scale() > 2) throw new BadRequestException("Approved amount can have at most 2 decimal places");
        if (approved.compareTo(requested) > 0) throw new BadRequestException("Approved amount cannot exceed the requested amount");
        // AI PRE_VERIFIED is not enough: every mandatory document's current upload needs officer verification.
        applicationDocumentGate.requireMandatoryOfficerVerified(application);
        application.setApprovedAmount(approved.setScale(2, java.math.RoundingMode.HALF_UP));
        applicationHistoryService.transition(application, ApplicationStatus.APPROVED,
                "APPLICATION_APPROVED", "Approved " + application.getApprovedAmount() + " of requested " + requested
                        + (request.getComment() != null ? " - " + request.getComment() : ""), officerUser);
        notificationService.notify(application.getUser(), NotificationType.LOAN_APPROVED, "Loan application approved",
                "Your loan application has been approved for ₹" + application.getApprovedAmount().toPlainString() + ".");
        return toDetailResponse(loanApplicationRepository.save(application));
    }

    @Transactional
    public OfficerApplicationResponse reject(Long applicationId, RejectionRequest request) {
        LoanApplicationEntity application = officerAccessService.forAction(applicationId);
        User officerUser = authenticatedUserProvider.getCurrentUser();
        applicationHistoryService.transition(application, ApplicationStatus.REJECTED,
                "APPLICATION_REJECTED", request.getReason(), officerUser);
        notificationService.notify(application.getUser(), NotificationType.APPLICATION_UPDATE, "Application decision",
                "Your loan application " + application.getApplicationNumber() + " could not be approved.");
        return toDetailResponse(loanApplicationRepository.save(application));
    }

    private LoanApplicationEntity findOrThrow(Long applicationId) {
        return loanApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found: " + applicationId));
    }

    private OfficerApplicationResponse toDetailResponse(LoanApplicationEntity a) {
        Map<String, String> answers = questionnaireAnswerRepository.findByApplication(a).stream()
                .collect(Collectors.toMap(ans -> ans.getQuestionDefinition().getQuestionKey(),
                        QuestionnaireAnswer::getAnswerValue, (x, y) -> y));

        List<com.loan.nexora.entity.Document> docEntities = documentRepository.findByApplication(a);
        java.util.Set<Long> currentIds = applicationDocumentGate.currentDocuments(a).values().stream()
                .map(com.loan.nexora.entity.Document::getId).collect(Collectors.toSet());
        Map<Long, com.loan.nexora.entity.DocumentVerification> verifications = new java.util.HashMap<>();
        documentVerificationRepository.findByDocumentIn(docEntities).forEach(v -> verifications.put(v.getDocument().getId(), v));
        List<DocumentResponse> documents = docEntities.stream()
                .map(d -> DocumentResponse.builder()
                        .aiVerificationStatus(verifications.get(d.getId()) != null ? verifications.get(d.getId()).getVerificationStatus() : null)
                        .officerDecision(verifications.get(d.getId()) != null ? verifications.get(d.getId()).getOfficerDecision() : null)
                        .officerRemarks(verifications.get(d.getId()) != null ? verifications.get(d.getId()).getOfficerRemarks() : null)
                        .current(d.getDocumentType() == null || currentIds.contains(d.getId()))
                        .id(d.getId())
                        .originalFileName(d.getOriginalFileName())
                        .contentType(d.getContentType())
                        .fileSize(d.getFileSize())
                        .documentTypeName(d.getDocumentType() != null ? d.getDocumentType().getDocumentName() : null)
                        .status(d.getStatus())
                        .uploadedAt(d.getUploadedAt())
                        .build())
                .toList();

        CalculatorResponse latestCalc = loanCalculationRepository.findFirstByApplicationOrderByIdDesc(a)
                .map(c -> CalculatorResponse.builder()
                        .applicationId(a.getId())
                        .schemeId(c.getLoanScheme().getId())
                        .schemeName(c.getLoanScheme().getSchemeName())
                        .loanAmount(c.getLoanAmount())
                        .annualInterestRate(c.getAnnualInterestRate())
                        .tenureMonths(c.getTenureMonths())
                        .monthlyEmi(c.getMonthlyEmi())
                        .totalInterest(c.getTotalInterest())
                        .totalRepayment(c.getTotalRepayment())
                        .moratoriumMonths(c.getMoratoriumMonths())
                        .isEstimate(true)
                        .calculatedAt(c.getCalculatedAt())
                        .build())
                .orElse(null);

        List<ApplicationHistoryResponse> history = applicationHistoryRepository.findByApplicationOrderByCreatedAtAsc(a).stream()
                .map(h -> ApplicationHistoryResponse.builder()
                        .id(h.getId())
                        .eventType(h.getEventType())
                        .previousStatus(h.getPreviousStatus())
                        .newStatus(h.getNewStatus())
                        .description(h.getDescription())
                        .performedByName(h.getPerformedBy() != null ? h.getPerformedBy().getFullName() : null)
                        .createdAt(h.getCreatedAt())
                        .build())
                .toList();

        return OfficerApplicationResponse.builder()
                .id(a.getId())
                .applicationNumber(a.getApplicationNumber())
                .applicantName(a.getUser().getFullName())
                .applicantEmail(a.getUser().getEmail())
                .applicantPhone(a.getUser().getPhone())
                .amountRequested(a.getAmountRequested())
                .approvedAmount(a.getApprovedAmount())
                .purpose(a.getPurpose())
                .category(a.getCategory())
                .status(a.getStatus())
                .schemeId(a.getLoanScheme() != null ? a.getLoanScheme().getId() : null)
                .schemeName(a.getLoanScheme() != null ? a.getLoanScheme().getSchemeName() : null)
                .questionnaireAnswers(answers)
                .documents(documents)
                .latestCalculation(latestCalc)
                .assignedOfficerName(a.getAssignedOfficer() != null ? a.getAssignedOfficer().getUser().getFullName() : null)
                .assignedAt(a.getAssignedAt())
                .history(history)
                .build();
    }
}
