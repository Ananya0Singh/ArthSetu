
package com.loan.nexora.service;

import com.loan.nexora.dto.AdminSchemeRequest;
import com.loan.nexora.dto.LoanSchemeResponse;
import com.loan.nexora.entity.LoanScheme;
import com.loan.nexora.exception.BadRequestException;
import com.loan.nexora.exception.DuplicateResourceException;
import com.loan.nexora.exception.ResourceNotFoundException;
import com.loan.nexora.repository.LoanSchemeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminSchemeService {

    private final LoanSchemeRepository repository;
    private final AdminAuditService auditService;

    @Transactional(readOnly = true)
    public List<LoanSchemeResponse> listAll() {
        return repository.findAll()
                .stream()
                .map(AdminSchemeService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public LoanSchemeResponse get(Long id) {
        return toResponse(find(id));
    }

    @Transactional
    public LoanSchemeResponse create(AdminSchemeRequest r) {
        validate(r);

        String code = r.getSchemeCode()
                .trim()
                .toUpperCase(java.util.Locale.ROOT);

        if (repository.findBySchemeCode(code).isPresent()) {
            throw new DuplicateResourceException(
                    "A scheme with this code already exists"
            );
        }

        LoanScheme scheme = LoanScheme.builder()
                .schemeCode(code)
                .build();

        apply(scheme, r);

        scheme.setActive(r.getActive() == null || r.getActive());

        LoanScheme saved = repository.save(scheme);

        auditService.log(
                "SCHEME_CREATED",
                "SCHEME",
                saved.getId(),
                "Scheme " + saved.getSchemeCode() + " created"
        );

        return toResponse(saved);
    }

    @Transactional
    public LoanSchemeResponse update(Long id, AdminSchemeRequest r) {
        validate(r);

        LoanScheme scheme = find(id);

        String code = r.getSchemeCode()
                .trim()
                .toUpperCase(java.util.Locale.ROOT);

        if (!code.equals(scheme.getSchemeCode())) {
            throw new BadRequestException(
                    "The scheme code cannot be changed"
            );
        }

        apply(scheme, r);

        if (r.getActive() != null) {
            scheme.setActive(r.getActive());
        }

        LoanScheme saved = repository.save(scheme);

        auditService.log(
                "SCHEME_UPDATED",
                "SCHEME",
                saved.getId(),
                "Scheme " + saved.getSchemeCode() + " updated"
        );

        return toResponse(saved);
    }

    @Transactional
    public LoanSchemeResponse setActive(Long id, boolean active) {
        LoanScheme scheme = find(id);
        scheme.setActive(active);

        LoanScheme saved = repository.save(scheme);

        auditService.log(
                active ? "SCHEME_ACTIVATED" : "SCHEME_DEACTIVATED",
                "SCHEME",
                saved.getId(),
                "Scheme " + saved.getSchemeCode()
        );

        return toResponse(saved);
    }

    private LoanScheme find(Long id) {
        return repository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Loan scheme not found: " + id
                        )
                );
    }

    static void validate(AdminSchemeRequest r) {

        if (r.getMinLoanAmount() != null
                && r.getMaxLoanAmount() != null
                && r.getMinLoanAmount().compareTo(r.getMaxLoanAmount()) > 0) {

            throw new BadRequestException(
                    "Minimum loan amount cannot exceed the maximum"
            );
        }

        if (r.getMinFamilyIncome() != null
                && r.getMaxFamilyIncome() != null
                && r.getMinFamilyIncome()
                .compareTo(r.getMaxFamilyIncome()) > 0) {

            throw new BadRequestException(
                    "Minimum family income cannot exceed the maximum"
            );
        }
    }

    private static void apply(LoanScheme s, AdminSchemeRequest r) {

        s.setSchemeName(r.getSchemeName().trim());
        s.setSchemeType(r.getSchemeType());
        s.setDescription(r.getDescription());

        s.setMinFamilyIncome(r.getMinFamilyIncome());
        s.setMaxFamilyIncome(r.getMaxFamilyIncome());

        s.setMinLoanAmount(r.getMinLoanAmount());
        s.setMaxLoanAmount(r.getMaxLoanAmount());

        s.setInterestRate(r.getInterestRate());
        s.setMoratoriumMonths(r.getMoratoriumMonths());

        s.setInterestRateNote(r.getInterestRateNote());
        s.setMoratoriumNote(r.getMoratoriumNote());
        s.setSubsidyNote(r.getSubsidyNote());
        s.setMaxProjectCost(r.getMaxProjectCost());

        s.setSourceName(r.getSourceName());
        s.setSourceUrl(r.getSourceUrl());
        s.setLastVerifiedAt(r.getLastVerifiedAt());
    }

    static LoanSchemeResponse toResponse(LoanScheme s) {

        return LoanSchemeResponse.builder()
                .id(s.getId())
                .schemeCode(s.getSchemeCode())
                .schemeName(s.getSchemeName())
                .schemeType(s.getSchemeType())
                .description(s.getDescription())

                .minFamilyIncome(s.getMinFamilyIncome())
                .maxFamilyIncome(s.getMaxFamilyIncome())

                .minLoanAmount(s.getMinLoanAmount())
                .maxLoanAmount(s.getMaxLoanAmount())
                .maxProjectCost(s.getMaxProjectCost())

                .interestRate(s.getInterestRate())
                .interestRateNote(s.getInterestRateNote())

                .moratoriumMonths(s.getMoratoriumMonths())
                .moratoriumNote(s.getMoratoriumNote())

                .subsidyNote(s.getSubsidyNote())

                .eligibleProjectTypes(s.getEligibleProjectTypes())
                .eligibleEducationStatuses(s.getEligibleEducationStatuses())

                .sourceName(s.getSourceName())
                .sourceUrl(s.getSourceUrl())
                .lastVerifiedAt(s.getLastVerifiedAt())

                .active(s.isActive())
                .build();
    }
}
