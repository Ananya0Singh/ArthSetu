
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

@Service
@RequiredArgsConstructor
public class CalculatorService {

    private final LoanApplicationService loanApplicationService;
    private final LoanSchemeService loanSchemeService;
    private final QuestionnaireCompletionChecker completionChecker;
    private final QuestionnaireAnswerRepository questionnaireAnswerRepository;
    private final LoanCalculationRepository loanCalculationRepository;

    /**
     * Returns the selected scheme details before using the calculator.
     */
    public LoanSchemeResponse getSelectedSchemeSummary(Long applicationId) {

        LoanApplicationEntity application =
                loanApplicationService.findOwnedOrThrow(applicationId);

        LoanScheme scheme = requireSelectedScheme(application);

        return loanSchemeService.getSchemeById(scheme.getId());
    }

    /**
     * Calculates EMI and saves the financial calculation.
     */
    @Transactional
    public CalculatorResponse calculate(Long applicationId, CalculatorRequest request) {

        LoanApplicationEntity application =
                loanApplicationService.findOwnedOrThrow(applicationId);

        LoanScheme scheme = requireSelectedScheme(application);

        if (request == null) {
            throw new BadRequestException("Calculator request cannot be empty.");
        }

        if (!completionChecker.isComplete(application)) {
            throw new BadRequestException(
                    "Please complete the questionnaire before using the calculator"
            );
        }

        // Validate requested loan amount
        BigDecimal requestedAmount = request.getLoanAmount();

        if (requestedAmount == null || requestedAmount.signum() <= 0) {
            throw new BadRequestException(
                    "Please enter a valid loan amount."
            );
        }

        // Get configured scheme limits
        BigDecimal minimumAmount = scheme.getMinLoanAmount();
        BigDecimal maximumAmount = scheme.getMaxLoanAmount();

        // Check minimum only when configured
        boolean belowMinimum = minimumAmount != null
                && requestedAmount.compareTo(minimumAmount) < 0;

        // Check maximum only when configured
        boolean aboveMaximum = maximumAmount != null
                && requestedAmount.compareTo(maximumAmount) > 0;

        if (belowMinimum || aboveMaximum) {

            throw new BadRequestException(
                    "Loan amount must be within the configured limits for "
                            + scheme.getSchemeName()
                            + ". Minimum: "
                            + (minimumAmount != null
                            ? minimumAmount.toPlainString()
                            : "Not specified")
                            + ", Maximum: "
                            + (maximumAmount != null
                            ? maximumAmount.toPlainString()
                            : "Not specified")
            );
        }

        // Validate tenure
        if (request.getTenureMonths() == null
                || request.getTenureMonths() <= 0) {

            throw new BadRequestException(
                    "Please enter a valid loan tenure."
            );
        }

        // Validate scheme interest rate
        if (scheme.getInterestRate() == null
                || scheme.getInterestRate() < 0) {

            throw new BadRequestException(
                    "Interest rate is not configured correctly for this scheme."
            );
        }

        // Calculate EMI using the selected scheme's interest rate
        BigDecimal annualInterestRate =
                BigDecimal.valueOf(scheme.getInterestRate());

        EmiCalculator.Result result = EmiCalculator.calculate(
                requestedAmount,
                annualInterestRate,
                request.getTenureMonths()
        );

        // Save calculation
        LoanCalculation calculation = LoanCalculation.builder()
                .application(application)
                .loanScheme(scheme)
                .loanAmount(requestedAmount)
                .annualInterestRate(annualInterestRate)
                .tenureMonths(request.getTenureMonths())
                .monthlyEmi(result.monthlyEmi())
                .totalInterest(result.totalInterest())
                .totalRepayment(result.totalRepayment())
                .moratoriumMonths(scheme.getMoratoriumMonths())
                .build();

        LoanCalculation saved =
                loanCalculationRepository.save(calculation);

        return toResponse(saved, scheme, application);
    }

    /**
     * Returns the latest saved calculation.
     */
    public CalculatorResponse getLatest(Long applicationId) {

        LoanApplicationEntity application =
                loanApplicationService.findOwnedOrThrow(applicationId);

        LoanScheme scheme = requireSelectedScheme(application);

        Optional<LoanCalculation> latest =
                loanCalculationRepository
                        .findFirstByApplicationOrderByIdDesc(application)
                        .filter(c -> c.getLoanScheme() != null
                                && c.getLoanScheme().getId().equals(scheme.getId()));

        if (latest.isEmpty()) {

            return CalculatorResponse.builder()
                    .applicationId(application.getId())
                    .schemeId(scheme.getId())
                    .schemeName(scheme.getSchemeName())
                    .annualInterestRate(
                            scheme.getInterestRate() != null
                                    ? BigDecimal.valueOf(scheme.getInterestRate())
                                    : null
                    )
                    .moratoriumMonths(scheme.getMoratoriumMonths())
                    .isEstimate(true)
                    .build();
        }

        return toResponse(latest.get(), scheme, application);
    }

    /**
     * Ensures that a scheme has been selected.
     */
    private LoanScheme requireSelectedScheme(
            LoanApplicationEntity application) {

        LoanScheme scheme = application.getLoanScheme();

        if (scheme == null) {
            throw new BadRequestException(
                    "Please select a scheme before using the calculator"
            );
        }

        return scheme;
    }

    /**
     * Converts saved calculation into response.
     */
    private CalculatorResponse toResponse(
            LoanCalculation calc,
            LoanScheme scheme,
            LoanApplicationEntity application) {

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
                .affordability(
                        buildAffordability(application, calc.getMonthlyEmi())
                )
                .build();
    }

    /**
     * Calculates basic affordability information.
     * Returns null if the required financial answers are unavailable.
     */
    private AffordabilityInfo buildAffordability(
            LoanApplicationEntity application,
            BigDecimal emi) {

        Map<String, String> answers =
                questionnaireAnswerRepository
                        .findByApplication(application)
                        .stream()
                        .collect(Collectors.toMap(
                                a -> a.getQuestionDefinition().getQuestionKey(),
                                a -> a.getAnswerValue(),
                                (a, b) -> b
                        ));

        BigDecimal income = decimal(answers.get("monthlyIncome"));
        BigDecimal expenses = decimal(answers.get("monthlyExpenses"));
        BigDecimal emiExisting = decimal(answers.get("existingEmi"));

        if (income == null
                || expenses == null
                || emiExisting == null
                || emi == null) {

            return null;
        }

        BigDecimal available =
                income.subtract(expenses).subtract(emiExisting);

        BigDecimal remaining = available.subtract(emi);

        String message =
                "Financial estimate — informational affordability view only, not an eligibility decision. "
                        + "Based on the financial information you provided, your remaining monthly amount after existing "
                        + "expenses/EMI and this estimated EMI is approximately "
                        + remaining + ".";

        return AffordabilityInfo.builder()
                .monthlyIncome(income)
                .monthlyExpenses(expenses)
                .existingEmi(emiExisting)
                .availableMonthlyIncome(available)
                .remainingAfterEmi(remaining)
                .message(message)
                .build();
    }

    /**
     * Safely converts a string into BigDecimal.
     */
    private BigDecimal decimal(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        try {
            return new BigDecimal(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
