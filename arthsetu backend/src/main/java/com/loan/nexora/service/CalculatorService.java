package com.loan.nexora.service;

import com.loan.nexora.dto.AffordabilityInfo;
import com.loan.nexora.dto.CalculatorRequest;
import com.loan.nexora.dto.CalculatorResponse;
import com.loan.nexora.dto.LoanSchemeResponse;
import com.loan.nexora.entity.LoanApplicationEntity;
import com.loan.nexora.entity.LoanCalculation;
import com.loan.nexora.entity.LoanScheme;
import com.loan.nexora.exception.BadRequestException;
import com.loan.nexora.repository.LoanCalculationRepository;
import com.loan.nexora.repository.QuestionnaireAnswerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Phase 4: the financial-planning calculator that sits between scheme
 * selection and (future) document consent. Every number the user can
 * influence (loan amount, tenure) is validated against the SELECTED
 * scheme's own configured range; the interest rate always comes from
 * that scheme, never from the request.
 */
@Service
@RequiredArgsConstructor
public class CalculatorService {

    private final LoanApplicationService loanApplicationService;
    private final LoanSchemeService loanSchemeService;
    private final QuestionnaireCompletionChecker completionChecker;
    private final QuestionnaireAnswerRepository questionnaireAnswerRepository;
    private final LoanCalculationRepository loanCalculationRepository;

    /** Part 2: the scheme terms shown before the calculator — "selected potentially suitable scheme", never "approved". */
    public LoanSchemeResponse getSelectedSchemeSummary(Long applicationId) {
        LoanApplicationEntity application = loanApplicationService.findOwnedOrThrow(applicationId);
        LoanScheme scheme = requireSelectedScheme(application);
        return loanSchemeService.getSchemeById(scheme.getId());
    }

    @Transactional
    public CalculatorResponse calculate(Long applicationId, CalculatorRequest request) {
        LoanApplicationEntity application = loanApplicationService.findOwnedOrThrow(applicationId);
        LoanScheme scheme = requireSelectedScheme(application);

        if (!completionChecker.isComplete(application)) {
            throw new BadRequestException("Please complete the questionnaire before using the calculator");
        }
        if (request.getLoanAmount().compareTo(scheme.getMinLoanAmount()) < 0
                || request.getLoanAmount().compareTo(scheme.getMaxLoanAmount()) > 0) {
            throw new BadRequestException("Loan amount must be between " + scheme.getMinLoanAmount()
                    + " and " + scheme.getMaxLoanAmount() + " for " + scheme.getSchemeName());
        }

        EmiCalculator.Result result = EmiCalculator.calculate(
                request.getLoanAmount(), BigDecimal.valueOf(scheme.getInterestRate()), request.getTenureMonths());

        LoanCalculation calculation = LoanCalculation.builder()
                .application(application)
                .loanScheme(scheme)
                .loanAmount(request.getLoanAmount())
                .annualInterestRate(BigDecimal.valueOf(scheme.getInterestRate()))
                .tenureMonths(request.getTenureMonths())
                .monthlyEmi(result.monthlyEmi())
                .totalInterest(result.totalInterest())
                .totalRepayment(result.totalRepayment())
                .moratoriumMonths(scheme.getMoratoriumMonths())
                .build();
        LoanCalculation saved = loanCalculationRepository.save(calculation);

        return toResponse(saved, scheme, application);
    }

    public CalculatorResponse getLatest(Long applicationId) {
        LoanApplicationEntity application = loanApplicationService.findOwnedOrThrow(applicationId);
        LoanScheme scheme = requireSelectedScheme(application);

        Optional<LoanCalculation> latest = loanCalculationRepository.findFirstByApplicationOrderByIdDesc(application)
                // A calculation made under a since-replaced scheme is stale — don't surface it as current.
                .filter(c -> c.getLoanScheme().getId().equals(scheme.getId()));

        if (latest.isEmpty()) {
            return CalculatorResponse.builder()
                    .applicationId(application.getId())
                    .schemeId(scheme.getId())
                    .schemeName(scheme.getSchemeName())
                    .annualInterestRate(BigDecimal.valueOf(scheme.getInterestRate()))
                    .moratoriumMonths(scheme.getMoratoriumMonths())
                    .isEstimate(true)
                    .build();
        }

        return toResponse(latest.get(), scheme, application);
    }

    private LoanScheme requireSelectedScheme(LoanApplicationEntity application) {
        LoanScheme scheme = application.getLoanScheme();
        if (scheme == null) {
            throw new BadRequestException("Please select a scheme before using the calculator");
        }
        return scheme;
    }

    private CalculatorResponse toResponse(LoanCalculation calc, LoanScheme scheme, LoanApplicationEntity application) {
        return CalculatorResponse.builder()
                .applicationId(application.getId())
                .schemeId(scheme.getId())
                .schemeName(scheme.getSchemeName())
                .loanAmount(calc.getLoanAmount())
                .annualInterestRate(calc.getAnnualInterestRate())
                .tenureMonths(calc.getTenureMonths())
                .monthlyEmi(calc.getMonthlyEmi())
                .totalInterest(calc.getTotalInterest())
                .totalRepayment(calc.getTotalRepayment())
                .moratoriumMonths(calc.getMoratoriumMonths())
                .isEstimate(true)
                .calculatedAt(calc.getCalculatedAt())
                .affordability(buildAffordability(application, calc.getMonthlyEmi()))
                .build();
    }

    /**
     * Purely informational — never phrased as eligibility/approval. Null
     * if the questionnaire doesn't have all three figures answered
     * (never fabricated).
     */
    private AffordabilityInfo buildAffordability(LoanApplicationEntity application, BigDecimal emi) {
        Map<String, String> answers = questionnaireAnswerRepository.findByApplication(application).stream()
                .collect(Collectors.toMap(a -> a.getQuestionDefinition().getQuestionKey(),
                        a -> a.getAnswerValue(), (a, b) -> b));

        BigDecimal income = decimal(answers.get("monthlyIncome"));
        BigDecimal expenses = decimal(answers.get("monthlyExpenses"));
        BigDecimal emiExisting = decimal(answers.get("existingEmi"));
        if (income == null || expenses == null || emiExisting == null) {
            return null;
        }

        BigDecimal available = income.subtract(expenses).subtract(emiExisting);
        BigDecimal remaining = available.subtract(emi);
        String message = "Financial estimate — informational affordability view only, not an eligibility decision. "
                + "Based on the financial information you provided, your remaining monthly amount after existing "
                + "expenses/EMI and this estimated EMI is approximately " + remaining + ".";

        return AffordabilityInfo.builder()
                .monthlyIncome(income)
                .monthlyExpenses(expenses)
                .existingEmi(emiExisting)
                .availableMonthlyIncome(available)
                .remainingAfterEmi(remaining)
                .message(message)
                .build();
    }

    private BigDecimal decimal(String value) {
        if (value == null) return null;
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
