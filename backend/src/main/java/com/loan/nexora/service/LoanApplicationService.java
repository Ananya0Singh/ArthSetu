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
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Owns the LoanApplicationEntity aggregate: creation, listing, status
 * tracking, editing/deleting drafts, and submission.
 *
 * Phase 3 revision: a DRAFT application can now exist with NO scheme
 * selected — the applicant picks one only after the questionnaire →
 * recommendation flow (see SchemeRecommendationService.selectRecommendation,
 * which calls applySelectedScheme() below once it has verified the
 * scheme is a valid recommendation). Everything here that reads
 * loanScheme must therefore be null-safe.
 *
 * Questionnaire completeness is checked via QuestionnaireCompletionChecker
 * rather than QuestionnaireService directly, to avoid a circular bean
 * dependency (QuestionnaireService already depends on this class for
 * ownership checks).
 */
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
    public LoanApplicationResponse createApplication(CreateLoanApplicationRequest request) {
        User user = authenticatedUserProvider.getCurrentUser();

        // No scheme yet, deliberately — the applicant selects one later,
        // after seeing their recommendations.
        LoanApplicationEntity application = LoanApplicationEntity.builder()
                .applicationNumber(applicationNumberGenerator.generateNext())
                .user(user)
                .amountRequested(request.getAmountRequested())
                .purpose(request.getPurpose())
                .status(ApplicationStatus.DRAFT)
                .build();

        LoanApplicationEntity saved = loanApplicationRepository.save(application);
        applicationHistoryService.record(saved, "APPLICATION_CREATED", null, ApplicationStatus.DRAFT, "Application created", user);
        return toResponse(saved);
    }

    public List<LoanApplicationResponse> getMyApplications() {
        User user = authenticatedUserProvider.getCurrentUser();
        return loanApplicationRepository.findByUserOrderByCreatedAtDesc(user).stream()
                .map(this::toResponse)
                .toList();
    }

    public LoanApplicationResponse getMyApplicationById(Long applicationId) {
        return toResponse(findOwnedOrThrow(applicationId));
    }

    /**
     * Partial update: every field on the request is optional and only
     * applied when present. No schemeId path here — see
     * UpdateLoanApplicationRequest's Javadoc: scheme selection only
     * happens through the recommendation/select endpoint.
     *
     * If amountRequested changes and a scheme is currently selected, the
     * new amount is checked against that scheme's configured range. If
     * it no longer fits, the selection is cleared (never left invalid)
     * and the caller must reselect via recommendations.
     */
    @Transactional
    public LoanApplicationResponse updateApplication(Long applicationId, UpdateLoanApplicationRequest request) {
        LoanApplicationEntity application = findOwnedOrThrow(applicationId);

        if (application.getStatus() != ApplicationStatus.DRAFT) {
            throw new BadRequestException("Only applications in DRAFT status can be edited");
        }

        if (request.getAmountRequested() != null) {
            application.setAmountRequested(request.getAmountRequested());
            LoanScheme scheme = application.getLoanScheme();
            if (scheme != null && !amountFits(request.getAmountRequested(), scheme)) {
                application.setLoanScheme(null);
            }
        }
        if (request.getPurpose() != null) {
            application.setPurpose(request.getPurpose());
        }

        LoanApplicationEntity saved = loanApplicationRepository.save(application);
        return toResponse(saved);
    }

    @Transactional
    public void deleteApplication(Long applicationId) {
        LoanApplicationEntity application = findOwnedOrThrow(applicationId);

        if (application.getStatus() != ApplicationStatus.DRAFT) {
            throw new BadRequestException("Only applications in DRAFT status can be deleted");
        }

        loanApplicationRepository.delete(application);
    }

    @Transactional
    public LoanApplicationResponse submitApplication(Long applicationId) {
        LoanApplicationEntity application = findOwnedOrThrow(applicationId);

        if (application.getStatus() != ApplicationStatus.DRAFT) {
            throw new BadRequestException("Only applications in DRAFT status can be submitted");
        }

        if (application.getLoanScheme() == null) {
            throw new BadRequestException("Please select a scheme before submitting your application");
        }

        if (!questionnaireCompletionChecker.isComplete(application)) {
            throw new BadRequestException(
                    "Please complete the questionnaire before submitting your application");
        }

        applicationDocumentGate.requireMandatoryUploaded(application);

        applicationHistoryService.transition(application, ApplicationStatus.SUBMITTED,
                "APPLICATION_SUBMITTED", "Application submitted by customer", application.getUser());
        application.setSubmittedAt(LocalDateTime.now());
        LoanApplicationEntity saved = loanApplicationRepository.save(application);
        notificationService.notify(application.getUser(), NotificationType.APPLICATION_UPDATE, "Application submitted",
                "Your loan application " + application.getApplicationNumber() + " has been submitted for review.");
        return toResponse(saved);
    }

    /** Customer confirms they've provided what the officer asked for. Does NOT auto-approve. */
    @Transactional
    public LoanApplicationResponse resubmitInformation(Long applicationId) {
        LoanApplicationEntity application = findOwnedOrThrow(applicationId);
        if (application.getStatus() == ApplicationStatus.ADDITIONAL_INFORMATION_REQUIRED) {
            applicationDocumentGate.requireMandatoryUploaded(application); // replacements must be in place
        }
        applicationHistoryService.transition(application, ApplicationStatus.UNDER_REVIEW,
                "ADDITIONAL_DOCUMENTS_SUBMITTED", "Customer provided the requested information", application.getUser());
        LoanApplicationEntity saved = loanApplicationRepository.save(application);
        return toResponse(saved);
    }

    public List<com.loan.nexora.dto.ApplicationHistoryResponse> getHistory(Long applicationId) {
        LoanApplicationEntity application = findOwnedOrThrow(applicationId);
        return applicationHistoryRepository.findByApplicationOrderByCreatedAtAsc(application).stream()
                .map(h -> com.loan.nexora.dto.ApplicationHistoryResponse.builder()
                        .id(h.getId())
                        .eventType(h.getEventType())
                        .previousStatus(h.getPreviousStatus())
                        .newStatus(h.getNewStatus())
                        .description(h.getDescription())
                        .performedByName(h.getPerformedBy() != null ? h.getPerformedBy().getFullName() : null)
                        .createdAt(h.getCreatedAt())
                        .build())
                .toList();
    }

    private static final java.util.Map<String, String> LABELS = java.util.Map.ofEntries(
            java.util.Map.entry("APPLICATION_CREATED", "Application created"),
            java.util.Map.entry("QUESTIONNAIRE_COMPLETED", "Questionnaire completed"),
            java.util.Map.entry("DOCUMENT_UPLOADED", "Document uploaded"),
            java.util.Map.entry("DOCUMENT_VERIFIED", "Document verified"),
            java.util.Map.entry("DOCUMENT_REJECTED", "Document rejected"),
            java.util.Map.entry("DOCUMENT_REQUEST_REUPLOAD", "Document re-upload requested"),
            java.util.Map.entry("APPLICATION_SUBMITTED", "Application submitted"),
            java.util.Map.entry("APPLICATION_ASSIGNED", "Officer assigned"),
            java.util.Map.entry("APPLICATION_REASSIGNED", "Officer reassigned"),
            java.util.Map.entry("REVIEW_STARTED", "Under review"),
            java.util.Map.entry("ADDITIONAL_INFORMATION_REQUESTED", "Additional documents/information requested"),
            java.util.Map.entry("ADDITIONAL_DOCUMENTS_SUBMITTED", "Requested information provided"),
            java.util.Map.entry("APPLICATION_APPROVED", "Application approved"),
            java.util.Map.entry("APPLICATION_REJECTED", "Application rejected"),
            java.util.Map.entry("LOAN_OFFER_ACCEPTED", "Loan offer accepted (prototype)"),
            java.util.Map.entry("LOAN_DISBURSED", "Loan disbursed (simulated)"),
            java.util.Map.entry("REPAYMENT_STARTED", "Repayment started"),
            java.util.Map.entry("LOAN_COMPLETED", "Loan completed"));

    /** Customer timeline, built from the existing append-only ApplicationHistory. */
    @Transactional(readOnly = true)
    public List<com.loan.nexora.dto.TimelineEventResponse> getTimeline(Long applicationId) {
        LoanApplicationEntity application = findOwnedOrThrow(applicationId);
        return applicationHistoryRepository.findByApplicationOrderByCreatedAtAsc(application).stream()
                .map(h -> com.loan.nexora.dto.TimelineEventResponse.builder().eventType(h.getEventType())
                        .label(LABELS.getOrDefault(h.getEventType(), h.getEventType()))
                        .description(h.getDescription()).status(h.getNewStatus()).at(h.getCreatedAt()).build())
                .toList();
    }

    public com.loan.nexora.dto.ApplicationStatusResponse getStatus(Long applicationId) {
        LoanApplicationEntity application = findOwnedOrThrow(applicationId);
        return com.loan.nexora.dto.ApplicationStatusResponse.builder()
                .status(application.getStatus())
                .message(statusMessage(application.getStatus()))
                .build();
    }

    private String statusMessage(ApplicationStatus status) {
        return switch (status) {
            case DRAFT -> "Your application is still a draft.";
            case PENDING_DOCUMENTS -> "Documents are pending.";
            case SUBMITTED -> "Your application has been submitted and is awaiting review.";
            case UNDER_REVIEW -> "Your application is currently under review.";
            case ADDITIONAL_INFORMATION_REQUIRED -> "Additional information has been requested — please check the details.";
            case APPROVED -> "Your application has been approved.";
            case REJECTED -> "Your application has been rejected.";
        };
    }

    /**
     * Fetches the loan application by id, scoped to the currently
     * authenticated customer. Never trusts a bare id without this
     * ownership check. Package-private so QuestionnaireService,
     * DocumentService and SchemeRecommendationService can reuse it
     * rather than re-implementing the same ownership check.
     */
    LoanApplicationEntity findOwnedOrThrow(Long applicationId) {
        User user = authenticatedUserProvider.getCurrentUser();
        return loanApplicationRepository.findByIdAndUser(applicationId, user)
                .orElseThrow(() -> new ResourceNotFoundException("Loan application not found: " + applicationId));
    }

    /**
     * Persists the scheme the customer picked from their recommendations.
     * Reuses the existing loanScheme field/relationship rather than adding
     * a separate "selectedScheme" column — application status is
     * deliberately left untouched (still DRAFT); selecting a scheme is not
     * submission. Package-private: SchemeRecommendationService is
     * responsible for verifying the scheme was actually a valid
     * recommendation before calling this.
     */
    @Transactional
    LoanApplicationResponse applySelectedScheme(LoanApplicationEntity application, LoanScheme scheme) {
        validateAmount(application.getAmountRequested(), scheme);
        application.setLoanScheme(scheme);
        LoanApplicationEntity saved = loanApplicationRepository.save(application);
        return toResponse(saved);
    }

    /**
     * Persists the applicant's chosen assistance category (from the
     * reserved "purposeCategory" questionnaire answer). Package-private:
     * only QuestionnaireService calls this, keeping the write encapsulated
     * in the aggregate's own service.
     */
    @Transactional
    void setApplicationCategory(LoanApplicationEntity application, String category) {
        application.setCategory(category);
        loanApplicationRepository.save(application);
    }

    /**
     * Checks the requested amount against the scheme's configured limits.
     * This is a data-entry sanity check only — it is NOT an eligibility
     * decision, which requires questionnaire information and later
     * verification. Package-private so SchemeRecommendationService can
     * reuse it when re-validating amount against a newly selected scheme.
     */
    void validateAmount(BigDecimal amountRequested, LoanScheme scheme) {
        if (!amountFits(amountRequested, scheme)) {
            throw new BadRequestException(
                    "Amount requested must be between " + scheme.getMinLoanAmount()
                            + " and " + scheme.getMaxLoanAmount() + " for " + scheme.getSchemeName());
        }
    }

    private boolean amountFits(BigDecimal amountRequested, LoanScheme scheme) {
        return amountRequested.compareTo(scheme.getMinLoanAmount()) >= 0
                && amountRequested.compareTo(scheme.getMaxLoanAmount()) <= 0;
    }

    /** Used by QuestionnaireService when a category change invalidates the current selection. */
    @Transactional
    void clearSelectedScheme(LoanApplicationEntity application) {
        application.setLoanScheme(null);
        loanApplicationRepository.save(application);
    }

    private LoanApplicationResponse toResponse(LoanApplicationEntity application) {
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
