
package com.loan.nexora.service;

import com.loan.nexora.dto.LoanSchemeResponse;
import com.loan.nexora.entity.LoanScheme;
import com.loan.nexora.entity.SchemeType;
import com.loan.nexora.exception.ResourceNotFoundException;
import com.loan.nexora.repository.LoanSchemeRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LoanSchemeService {

    private final LoanSchemeRepository loanSchemeRepository;

    // Get all active schemes
    public List<LoanSchemeResponse> getAllActiveSchemes() {

        return loanSchemeRepository.findByActiveTrue()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // Get active schemes by category
    public List<LoanSchemeResponse> getActiveSchemesByType(SchemeType schemeType) {

        return loanSchemeRepository
                .findBySchemeTypeAndActiveTrue(schemeType)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // Get one active scheme by ID
    public LoanSchemeResponse getSchemeById(Long id) {

        return toResponse(findActiveOrThrow(id));
    }

    // Used by LoanApplicationService
    // Never bypass the active scheme check
    protected LoanScheme findActiveOrThrow(Long id) {

        LoanScheme scheme = loanSchemeRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Loan scheme not found: " + id
                        )
                );

        if (!scheme.isActive()) {
            throw new ResourceNotFoundException(
                    "Loan scheme not found: " + id
            );
        }

        return scheme;
    }

    // Convert entity into response DTO
    private LoanSchemeResponse toResponse(LoanScheme scheme) {

        return LoanSchemeResponse.builder()
                .id(scheme.getId())
                .schemeCode(scheme.getSchemeCode())
                .schemeName(scheme.getSchemeName())
                .schemeType(scheme.getSchemeType())
                .description(scheme.getDescription())

                .minFamilyIncome(scheme.getMinFamilyIncome())
                .maxFamilyIncome(scheme.getMaxFamilyIncome())

                .minLoanAmount(scheme.getMinLoanAmount())
                .maxLoanAmount(scheme.getMaxLoanAmount())
                .maxProjectCost(scheme.getMaxProjectCost())

                .interestRate(scheme.getInterestRate())
                .interestRateNote(scheme.getInterestRateNote())

                .moratoriumMonths(scheme.getMoratoriumMonths())
                .moratoriumNote(scheme.getMoratoriumNote())

                .subsidyNote(scheme.getSubsidyNote())

                .eligibleProjectTypes(scheme.getEligibleProjectTypes())
                .eligibleEducationStatuses(scheme.getEligibleEducationStatuses())

                .sourceName(scheme.getSourceName())
                .sourceUrl(scheme.getSourceUrl())
                .lastVerifiedAt(scheme.getLastVerifiedAt())

                .active(scheme.isActive())
                .build();
    }
}
