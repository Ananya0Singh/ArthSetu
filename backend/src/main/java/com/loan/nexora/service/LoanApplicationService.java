
package com.loan.nexora.service;

import com.loan.nexora.dto.CreateLoanApplicationRequest;
import com.loan.nexora.dto.LoanApplicationResponse;
import com.loan.nexora.dto.UpdateLoanApplicationRequest;
import com.loan.nexora.entity.*;
import com.loan.nexora.exception.BadRequestException;
import com.loan.nexora.exception.ResourceNotFoundException;
import com.loan.nexora.repository.DocumentRepository;
import com.loan.nexora.repository.LoanApplicationRepository;
import com.loan.nexora.repository.RequiredDocumentRepository;
import com.loan.nexora.security.AuthenticatedUserProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class LoanApplicationService {

    private final LoanApplicationRepository loanApplicationRepository;
    private final LoanSchemeService loanSchemeService;
    private final ApplicationNumberGenerator applicationNumberGenerator;
    private final QuestionnaireCompletionChecker questionnaireCompletionChecker;
    private final RequiredDocumentRepository requiredDocumentRepository;
    private final DocumentRepository documentRepository;
    private final RequiredDocumentResolver requiredDocumentResolver;
    private final ApplicationDocumentGate applicationDocumentGate;
    private final NotificationService notificationService;
    private final AuthenticatedUserProvider authenticatedUserProvider;
    private final ApplicationHistoryService applicationHistoryService;
    private final com.loan.nexora.repository.ApplicationHistoryRepository applicationHistoryRepository;

    @Transactional
    public LoanApplicationResponse createApplication(
            CreateLoanApplicationRequest request) {

        User user = authenticatedUserProvider.getCurrentUser();

        LoanApplicationEntity application = LoanApplicationEntity.builder()
                .applicationNumber(applicationNumberGenerator.generateNext())
                .user(user)
                .amountRequested(request.getAmountRequested())
                .purpose(request.getPurpose())
                .status(ApplicationStatus.DRAFT)
                .build();

        LoanApplicationEntity saved =
                loanApplicationRepository.save(application);

        applicationHistoryService.record(
                saved,
                "APPLICATION_CREATED",
                null,
                ApplicationStatus.DRAFT,
                "Application created",
                user
        );

        return toResponse(saved);
    }

    public List<LoanApplicationResponse> getMyApplications() {

        User user = authenticatedUserProvider.getCurrentUser();

        return loanApplicationRepository
                .findByUserOrderByCreatedAtDesc(user)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public LoanApplicationResponse getMyApplicationById(Long applicationId) {
        return toResponse(findOwnedOrThrow(applicationId));
    }

    @Transactional
    public LoanApplicationResponse updateApplication(
            Long applicationId,
            UpdateLoanApplicationRequest request) {

        LoanApplicationEntity application =
                findOwnedOrThrow(applicationId);

        if (application.getStatus() != ApplicationStatus.DRAFT) {
            throw new BadRequestException(
                    "Only applications in DRAFT status can be edited"
            );
        }

        if (request.getAmountRequested() != null) {

            application.setAmountRequested(request.getAmountRequested());

            LoanScheme scheme = application.getLoanScheme();

            if (scheme != null
                    && !amountFits(request.getAmountRequested(), scheme)) {

                application.setLoanScheme(null);
            }
        }

        if (request.getPurpose() != null) {
            application.setPurpose(request.getPurpose());
        }

        LoanApplicationEntity saved =
                loanApplicationRepository.save(application);

        return toResponse(saved);
    }

    @Transactional
    public void deleteApplication(Long applicationId) {

        LoanApplicationEntity application =
                findOwnedOrThrow(applicationId);

        if (application.getStatus() != ApplicationStatus.DRAFT) {
            throw new BadRequestException(
                    "Only applications in DRAFT status can be deleted"
            );
        }

        loanApplicationRepository.delete(application);
    }

    @Transactional
    public LoanApplicationResponse submitApplication(Long applicationId) {

        LoanApplicationEntity application =
                findOwnedOrThrow(applicationId);

        if (application.getStatus() != ApplicationStatus.DRAFT) {
            throw new BadRequestException(
                    "Only applications in DRAFT status can be submitted"
            );
        }

        if (application.getLoanScheme() == null) {
            throw new BadRequestException(
                    "Please select a scheme before submitting your application"
            );
        }

        if (!questionnaireCompletionChecker.isComplete(application)) {
            throw new BadRequestException(
                    "Please complete the questionnaire before submitting your application"
            );
        }

        applicationDocumentGate.requireMandatoryUploaded(application);

        applicationHistoryService.transition(
                application,
                ApplicationStatus.SUBMITTED,
                "APPLICATION_SUBMITTED",
                "Application submitted by customer",
                application.getUser()
        );

        application.setSubmittedAt(LocalDateTime.now());

        LoanApplicationEntity saved =
                loanApplicationRepository.save(application);

        notificationService.notify(
                application.getUser(),
                NotificationType.APPLICATION_UPDATE,
                "Application submitted",
                "Your loan application "
                        + application.getApplicationNumber()
                        + " has been submitted for review."
        );

        return toResponse(saved);
    }

    @Transactional
    public LoanApplicationResponse resubmitInformation(Long applicationId) {

        LoanApplicationEntity application =
                findOwnedOrThrow(applicationId);

        if (application.getStatus()
                == ApplicationStatus.ADDITIONAL_INFORMATION_REQUIRED) {

            applicationDocumentGate.requireMandatoryUploaded(application);
        }

        applicationHistoryService.transition(
                application,
                ApplicationStatus.UNDER_REVIEW,
                "ADDITIONAL_DOCUMENTS_SUBMITTED",
                "Customer provided the requested information",
                application.getUser()
        );

        LoanApplicationEntity saved =
                loanApplicationRepository.save(application);

        return toResponse(saved);
    }

    public List<com.loan.nexora.dto.ApplicationHistoryResponse>
    getHistory(Long applicationId) {

        LoanApplicationEntity application =
                findOwnedOrThrow(applicationId);

        return applicationHistoryRepository
                .findByApplicationOrderByCreatedAtAsc(application)
                .stream()
                .map(h ->
                        com.loan.nexora.dto.ApplicationHistoryResponse.builder()
                                .id(h.getId())
                                .eventType(h.getEventType())
                                .previousStatus(h.getPreviousStatus())
                                .newStatus(h.getNewStatus())
                                .description(h.getDescription())
                                .performedByName(
                                        h.getPerformedBy() != null
                                                ? h.getPerformedBy().getFullName()
                                                : null
                                )
                                .createdAt(h.getCreatedAt())
                                .build()
                )
                .toList();
    }

    private static final Map<String, String> LABELS = Map.ofEntries(
            Map.entry("APPLICATION_CREATED", "Application created"),
            Map.entry("QUESTIONNAIRE_COMPLETED", "Questionnaire completed"),
            Map.entry("DOCUMENT_UPLOADED", "Document uploaded"),
            Map.entry("DOCUMENT_VERIFIED", "Document verified"),
            Map.entry("DOCUMENT_REJECTED", "Document rejected"),
            Map.entry("DOCUMENT_REQUEST_REUPLOAD", "Document re-upload requested"),
            Map.entry("APPLICATION_SUBMITTED", "Application submitted"),
            Map.entry("APPLICATION_ASSIGNED", "Officer assigned"),
            Map.entry("APPLICATION_REASSIGNED", "Officer reassigned"),
            Map.entry("REVIEW_STARTED", "Under review"),
            Map.entry("ADDITIONAL_INFORMATION_REQUESTED",
                    "Additional documents/information requested"),
            Map.entry("ADDITIONAL_DOCUMENTS_SUBMITTED",
                    "Requested information provided"),
            Map.entry("APPLICATION_APPROVED", "Application approved"),
            Map.entry("APPLICATION_REJECTED", "Application rejected"),
            Map.entry("LOAN_OFFER_ACCEPTED", "Loan offer accepted (prototype)"),
            Map.entry("LOAN_DISBURSED", "Loan disbursed (simulated)"),
            Map.entry("REPAYMENT_STARTED", "Repayment started"),
            Map.entry("LOAN_COMPLETED", "Loan completed")
    );

    @Transactional(readOnly = true)
    public List<com.loan.nexora.dto.TimelineEventResponse>
    getTimeline(Long applicationId) {

        LoanApplicationEntity application =
                findOwnedOrThrow(applicationId);

        return applicationHistoryRepository
                .findByApplicationOrderByCreatedAtAsc(application)
                .stream()
                .map(h ->
                        com.loan.nexora.dto.TimelineEventResponse.builder()
                                .eventType(h.getEventType())
                                .label(LABELS.getOrDefault(
                                        h.getEventType(),
                                        h.getEventType()
                                ))
                                .description(h.getDescription())
                                .status(h.getNewStatus())
                                .at(h.getCreatedAt())
                                .build()
                )
                .toList();
    }

    public com.loan.nexora.dto.ApplicationStatusResponse
    getStatus(Long applicationId) {

        LoanApplicationEntity application =
                findOwnedOrThrow(applicationId);

        return com.loan.nexora.dto.ApplicationStatusResponse.builder()
                .status(application.getStatus())
                .message(statusMessage(application.getStatus()))
                .build();
    }

    private String statusMessage(ApplicationStatus status) {

        return switch (status) {
            case DRAFT -> "Your application is still a draft.";
            case PENDING_DOCUMENTS -> "Documents are pending.";
            case SUBMITTED ->
                    "Your application has been submitted and is awaiting review.";
            case UNDER_REVIEW ->
                    "Your application is currently under review.";
            case ADDITIONAL_INFORMATION_REQUIRED ->
                    "Additional information has been requested — please check the details.";
            case APPROVED -> "Your application has been approved.";
            case REJECTED -> "Your application has been rejected.";
        };
    }

    /**
     * Retrieves an application belonging to the authenticated customer.
     */
    LoanApplicationEntity findOwnedOrThrow(Long applicationId) {

        User user = authenticatedUserProvider.getCurrentUser();

        return loanApplicationRepository
                .findByIdAndUser(applicationId, user)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Loan application not found: " + applicationId
                        )
                );
    }

    /**
     * Saves the scheme selected from the recommendations.
     */
    @Transactional
    LoanApplicationResponse applySelectedScheme(
            LoanApplicationEntity application,
            LoanScheme scheme) {

        if (application == null) {
            throw new BadRequestException(
                    "Loan application not found"
            );
        }

        validateAmount(application.getAmountRequested(), scheme);

        application.setLoanScheme(scheme);

        LoanApplicationEntity saved =
                loanApplicationRepository.save(application);

        return toResponse(saved);
    }

    /**
     * Saves the applicant's selected assistance category.
     */
    @Transactional
    void setApplicationCategory(
            LoanApplicationEntity application,
            String category) {

        if (application == null) {
            throw new BadRequestException(
                    "Loan application not found"
            );
        }

        application.setCategory(category);

        loanApplicationRepository.save(application);
    }

    /**
     * Validates the requested amount against configured scheme limits.
     * A missing limit means that particular boundary is unspecified.
     */
    void validateAmount(
            BigDecimal amountRequested,
            LoanScheme scheme) {

        if (scheme == null) {
            throw new BadRequestException(
                    "Please select a valid loan scheme"
            );
        }

        if (amountRequested == null) {
            throw new BadRequestException(
                    "Please provide the requested loan amount"
            );
        }

        if (!amountFits(amountRequested, scheme)) {

            throw new BadRequestException(
                    "Amount requested must be within the configured loan limits for "
                            + scheme.getSchemeName()
            );
        }
    }

    /**
     * Null-safe loan amount comparison.
     */
    private boolean amountFits(
            BigDecimal amountRequested,
            LoanScheme scheme) {

        if (amountRequested == null || scheme == null) {
            return false;
        }

        BigDecimal minimumAmount = scheme.getMinLoanAmount();
        BigDecimal maximumAmount = scheme.getMaxLoanAmount();

        boolean aboveMinimum = minimumAmount == null
                || amountRequested.compareTo(minimumAmount) >= 0;

        boolean belowMaximum = maximumAmount == null
                || amountRequested.compareTo(maximumAmount) <= 0;

        return aboveMinimum && belowMaximum;
    }

    /**
     * Clears the selected scheme when the questionnaire category changes.
     */
    @Transactional
    void clearSelectedScheme(LoanApplicationEntity application) {

        if (application == null) {
            return;
        }

        application.setLoanScheme(null);

        loanApplicationRepository.save(application);
    }

    /**
     * Converts the entity into its response DTO.
     */
    private LoanApplicationResponse toResponse(
            LoanApplicationEntity application) {

        LoanScheme scheme = application.getLoanScheme();

        return LoanApplicationResponse.builder()
                .id(application.getId())
                .applicationNumber(application.getApplicationNumber())
                .schemeId(scheme != null ? scheme.getId() : null)
                .schemeName(scheme != null ? scheme.getSchemeName() : null)
                .category(application.getCategory())
                .amountRequested(application.getAmountRequested())
                .approvedAmount(application.getApprovedAmount())
                .purpose(application.getPurpose())
                .status(application.getStatus())
                .createdAt(application.getCreatedAt())
                .updatedAt(application.getUpdatedAt())
                .submittedAt(application.getSubmittedAt())
                .build();
    }
}
