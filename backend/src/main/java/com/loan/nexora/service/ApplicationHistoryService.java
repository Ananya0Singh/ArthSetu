package com.loan.nexora.service;

import com.loan.nexora.entity.*;
import com.loan.nexora.exception.BadRequestException;
import com.loan.nexora.repository.ApplicationHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Centralized, authoritative status-transition validation + the single
 * place that writes ApplicationHistory rows. No other service should
 * mutate LoanApplicationEntity status directly.
 */
@Service
@RequiredArgsConstructor
public class ApplicationHistoryService {

    private static final Map<ApplicationStatus, Set<ApplicationStatus>> ALLOWED = new EnumMap<>(ApplicationStatus.class);
    static {
        ALLOWED.put(ApplicationStatus.DRAFT, EnumSet.of(ApplicationStatus.PENDING_DOCUMENTS, ApplicationStatus.SUBMITTED));
        ALLOWED.put(ApplicationStatus.PENDING_DOCUMENTS, EnumSet.of(ApplicationStatus.SUBMITTED));
        ALLOWED.put(ApplicationStatus.SUBMITTED, EnumSet.of(ApplicationStatus.UNDER_REVIEW));
        ALLOWED.put(ApplicationStatus.UNDER_REVIEW, EnumSet.of(
                ApplicationStatus.ADDITIONAL_INFORMATION_REQUIRED, ApplicationStatus.APPROVED, ApplicationStatus.REJECTED));
        ALLOWED.put(ApplicationStatus.ADDITIONAL_INFORMATION_REQUIRED, EnumSet.of(ApplicationStatus.UNDER_REVIEW));
        ALLOWED.put(ApplicationStatus.APPROVED, EnumSet.noneOf(ApplicationStatus.class));
        ALLOWED.put(ApplicationStatus.REJECTED, EnumSet.noneOf(ApplicationStatus.class));
    }

    private final ApplicationHistoryRepository applicationHistoryRepository;

    @Transactional
    public void transition(LoanApplicationEntity application, ApplicationStatus newStatus,
                            String eventType, String description, User performedBy) {
        ApplicationStatus current = application.getStatus();
        if (!ALLOWED.getOrDefault(current, Set.of()).contains(newStatus)) {
            throw new BadRequestException("Cannot move application from " + current + " to " + newStatus);
        }
        application.setStatus(newStatus);
        record(application, eventType, current, newStatus, description, performedBy);
    }

    /** Records an event only the first time it happens for this application (e.g. QUESTIONNAIRE_COMPLETED). */
    @Transactional
    public void recordOnce(LoanApplicationEntity application, String eventType, String description, User performedBy) {
        if (applicationHistoryRepository.existsByApplicationAndEventType(application, eventType)) return;
        record(application, eventType, application.getStatus(), application.getStatus(), description, performedBy);
    }

    @Transactional
    public void record(LoanApplicationEntity application, String eventType,
                        ApplicationStatus previousStatus, ApplicationStatus newStatus,
                        String description, User performedBy) {
        applicationHistoryRepository.save(ApplicationHistory.builder()
                .application(application)
                .eventType(eventType)
                .previousStatus(previousStatus)
                .newStatus(newStatus)
                .description(description)
                .performedBy(performedBy)
                .build());
    }
}
