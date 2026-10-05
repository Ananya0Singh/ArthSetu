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
    private final LoanCalculationRepository loanCalculationRepository;
    private final AuthenticatedUserProvider authenticatedUserProvider;

    public List<OfficerApplicationSummaryResponse> listApplications(ApplicationStatus status, String applicationNumber, Long schemeId) {
        return loanApplicationRepository.findAll().stream()
                .filter(a -> a.getStatus() != ApplicationStatus.DRAFT)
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

    public OfficerApplicationResponse getApplicationDetails(Long applicationId) {
        return toDetailResponse(findOrThrow(applicationId));
    }

    @Transactional
    public OfficerApplicationResponse startReview(Long applicationId) {
        LoanApplicationEntity application = findOrThrow(applicationId);
        User officerUser = authenticatedUserProvider.getCurrentUser();

        if (application.getAssignedOfficer() == null) {
            LoanOfficer officer = loanOfficerRepository.findByUser(officerUser)
                    .orElseThrow(() -> new BadRequestException("Your account is not registered as a loan officer"));
            application.setAssignedOfficer(officer);
            application.setAssignedAt(java.time.LocalDateTime.now());
            applicationHistoryService.record(application, "APPLICATION_ASSIGNED", null, null,
                    "Assigned to officer " + officer.getEmployeeId(), officerUser);
        }

        applicationHistoryService.transition(application, ApplicationStatus.UNDER_REVIEW,
                "REVIEW_STARTED", "Officer started reviewing the application", officerUser);
        return toDetailResponse(loanApplicationRepository.save(application));
    }

    @Transactional
    public OfficerApplicationResponse requestAdditionalInformation(Long applicationId, AdditionalInformationRequest request) {
        LoanApplicationEntity application = findOrThrow(applicationId);
        User officerUser = authenticatedUserProvider.getCurrentUser();
        applicationHistoryService.transition(application, ApplicationStatus.ADDITIONAL_INFORMATION_REQUIRED,
                "ADDITIONAL_INFORMATION_REQUESTED", request.getComment(), officerUser);
        return toDetailResponse(loanApplicationRepository.save(application));
    }

    @Transactional
    public OfficerApplicationResponse approve(Long applicationId, ApprovalRequest request) {
        LoanApplicationEntity application = findOrThrow(applicationId);
        User officerUser = authenticatedUserProvider.getCurrentUser();
        applicationHistoryService.transition(application, ApplicationStatus.APPROVED,
                "APPLICATION_APPROVED", request.getComment(), officerUser);
        return toDetailResponse(loanApplicationRepository.save(application));
    }

    @Transactional
    public OfficerApplicationResponse reject(Long applicationId, RejectionRequest request) {
        LoanApplicationEntity application = findOrThrow(applicationId);
        User officerUser = authenticatedUserProvider.getCurrentUser();
        applicationHistoryService.transition(application, ApplicationStatus.REJECTED,
                "APPLICATION_REJECTED", request.getReason(), officerUser);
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

        List<DocumentResponse> documents = documentRepository.findByApplication(a).stream()
                .map(d -> DocumentResponse.builder()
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
