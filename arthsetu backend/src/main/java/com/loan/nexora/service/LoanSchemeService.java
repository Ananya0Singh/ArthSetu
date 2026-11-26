package com.loan.nexora.service;

import com.loan.nexora.dto.LoanSchemeResponse;
import com.loan.nexora.entity.LoanScheme;
import com.loan.nexora.exception.ResourceNotFoundException;
import com.loan.nexora.repository.LoanSchemeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class LoanSchemeService {

    private final LoanSchemeRepository loanSchemeRepository;

    public List<LoanSchemeResponse> getAllActiveSchemes() {
        return loanSchemeRepository.findByActiveTrue().stream()
                .map(this::toResponse)
                .toList();
    }

    public LoanSchemeResponse getSchemeById(Long id) {
        return toResponse(findActiveOrThrow(id));
    }

    /** Used by LoanApplicationService — never bypass the active check. */
    protected LoanScheme findActiveOrThrow(Long id) {
        LoanScheme scheme = loanSchemeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Loan scheme not found: " + id));
        if (!scheme.isActive()) {
            throw new ResourceNotFoundException("Loan scheme not found: " + id);
        }
        return scheme;
    }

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
                .interestRate(scheme.getInterestRate())
                .moratoriumMonths(scheme.getMoratoriumMonths())
                .eligibleProjectTypes(scheme.getEligibleProjectTypes())
                .eligibleEducationStatuses(scheme.getEligibleEducationStatuses())
                .sourceName(scheme.getSourceName())
                .sourceUrl(scheme.getSourceUrl())
                .lastVerifiedAt(scheme.getLastVerifiedAt())
                .build();
    }
}
