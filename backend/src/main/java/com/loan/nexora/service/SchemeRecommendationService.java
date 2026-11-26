package com.loan.nexora.service;

import com.loan.nexora.dto.*;
import com.loan.nexora.entity.*;
import com.loan.nexora.exception.BadRequestException;
import com.loan.nexora.repository.LoanSchemeRepository;
import com.loan.nexora.repository.QuestionnaireAnswerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Phase 3: transparent, rule-based scheme matching. Deliberately NOT an
 * LLM/AI integration — every criterion reads configured values from
 * LoanScheme in the database (or the applicant's own dynamic-questionnaire
 * answers), and every result explains itself with reasons. This is
 * ArthSetu's own compatibility assessment, never a lending decision or a
 * guarantee of approval.
 *
 * Revision note: answers now come from the dynamic QuestionnaireAnswer
 * model (keyed by questionKey) instead of the old fixed Questionnaire
 * entity — the matching criteria and weights are otherwise unchanged.
 */
@Service
@RequiredArgsConstructor
public class SchemeRecommendationService {

    private final LoanApplicationService loanApplicationService;
    private final LoanSchemeService loanSchemeService;
    private final QuestionnaireCompletionChecker completionChecker;
    private final QuestionnaireAnswerRepository questionnaireAnswerRepository;
    private final LoanSchemeRepository loanSchemeRepository;

    public List<SchemeRecommendationResponse> getRecommendations(Long applicationId) {
        LoanApplicationEntity application = loanApplicationService.findOwnedOrThrow(applicationId);
        Map<String, String> answers = requireCompleteAnswers(application);

        return loanSchemeRepository.findByActiveTrue().stream()
                .map(scheme -> computeMatch(application, answers, scheme))
                .sorted(Comparator.comparingInt(SchemeRecommendationResponse::getMatchScore).reversed())
                .toList();
    }

    @Transactional
    public LoanApplicationResponse selectRecommendation(Long applicationId, SelectRecommendationRequest request) {
        LoanApplicationEntity application = loanApplicationService.findOwnedOrThrow(applicationId);
        Map<String, String> answers = requireCompleteAnswers(application);

        LoanScheme scheme = loanSchemeService.findActiveOrThrow(request.getSchemeId());

        SchemeRecommendationResponse match = computeMatch(application, answers, scheme);
        if (match.getMatchStatus() != MatchStatus.POTENTIALLY_ELIGIBLE) {
            throw new BadRequestException(
                    "This scheme is not a valid recommendation for your application based on your current questionnaire answers.");
        }

        return loanApplicationService.applySelectedScheme(application, scheme);
    }

    private Map<String, String> requireCompleteAnswers(LoanApplicationEntity application) {
        if (!completionChecker.isComplete(application)) {
            throw new BadRequestException("Please complete the questionnaire before viewing recommendations.");
        }
        return questionnaireAnswerRepository.findByApplication(application).stream()
                .collect(Collectors.toMap(a -> a.getQuestionDefinition().getQuestionKey(),
                        QuestionnaireAnswer::getAnswerValue, (a, b) -> b));
    }

    /**
     * Scores one scheme against the application + questionnaire answers.
     *
     * A category gate runs first: if the applicant has indicated what
     * they need assistance for (LoanApplicationEntity.category) and it
     * doesn't match this scheme's type at all, the scheme is an
     * immediate NOT_MATCHED with no further scoring — recommending a
     * business scheme to someone who said they need an education loan
     * isn't useful, however the finer-grained numbers might line up.
     *
     * Past that gate, "hard" criteria (amount, income, project type —
     * each only when the scheme actually configures a bound/list) force
     * NOT_MATCHED when violated, since they represent the scheme's own
     * configured boundaries. "Soft" criteria (education, basic
     * affordability) only affect the score. A criterion the scheme
     * hasn't configured at all is excluded from both the score's
     * numerator and denominator — never scored as a silent zero.
     */
    private SchemeRecommendationResponse computeMatch(
            LoanApplicationEntity application, Map<String, String> answers, LoanScheme scheme) {

        if (application.getCategory() != null
                && !scheme.getSchemeType().matchesCategory(application.getCategory())) {
            return SchemeRecommendationResponse.builder()
                    .schemeId(scheme.getId())
                    .schemeName(scheme.getSchemeName())
                    .schemeType(scheme.getSchemeType())
                    .description(scheme.getDescription())
                    .interestRate(scheme.getInterestRate())
                    .maxLoanAmount(scheme.getMaxLoanAmount())
                    .moratoriumMonths(scheme.getMoratoriumMonths())
                    .matchStatus(MatchStatus.NOT_MATCHED)
                    .matchScore(0)
                    .reasons(List.of(reason(false,
                            "This scheme's category does not match what you indicated you need assistance for.")))
                    .build();
        }

        List<SchemeRecommendationReason> reasons = new ArrayList<>();
        int applicableWeight = 0;
        int earnedWeight = 0;
        boolean hardMismatch = false;


// ---- Amount compatibility (only when the scheme configures a limit) ----
        BigDecimal requestedAmount = application.getAmountRequested();
        BigDecimal minimumAmount = scheme.getMinLoanAmount();
        BigDecimal maximumAmount = scheme.getMaxLoanAmount();

// Do not assume missing limits are zero.
// A missing minimum or maximum means that particular boundary
// has not been configured for this scheme.
        if (minimumAmount != null || maximumAmount != null)
        {

            applicableWeight += RecommendationWeights.AMOUNT_WEIGHT;

            boolean aboveMinimum = minimumAmount == null
                    || requestedAmount.compareTo(minimumAmount) >= 0;

            boolean belowMaximum = maximumAmount == null
                    || requestedAmount.compareTo(maximumAmount) <= 0;

            if (aboveMinimum && belowMaximum)
            {
                earnedWeight += RecommendationWeights.AMOUNT_WEIGHT;
                reasons.add(reason(true,
                        "Your requested amount is within the configured scheme limits."));
            } else
            {
                hardMismatch = true;

                String minimumText = minimumAmount == null
                        ? "not specified"
                        : minimumAmount.toPlainString();

                String maximumText = maximumAmount == null
                        ? "not specified"
                        : maximumAmount.toPlainString();

                reasons.add(reason(false,
                        "Your requested amount is outside the configured scheme limits. Minimum: "
                                + minimumText + ", Maximum: " + maximumText + "."));
            }
        }


        // ---- Income compatibility (only if the scheme configures a bound) ----
        BigDecimal income = decimalAnswer(answers, "annualFamilyIncome");
        if (income != null && (scheme.getMinFamilyIncome() != null || scheme.getMaxFamilyIncome() != null)) {
            applicableWeight += RecommendationWeights.INCOME_WEIGHT;
            boolean aboveMin = scheme.getMinFamilyIncome() == null || income.compareTo(scheme.getMinFamilyIncome()) >= 0;
            boolean belowMax = scheme.getMaxFamilyIncome() == null || income.compareTo(scheme.getMaxFamilyIncome()) <= 0;
            if (aboveMin && belowMax) {
                earnedWeight += RecommendationWeights.INCOME_WEIGHT;
                reasons.add(reason(true, "Your annual family income matches the configured income criteria."));
            } else {
                hardMismatch = true;
                reasons.add(reason(false, "Your annual family income falls outside this scheme's configured income criteria."));
            }
        }

        // ---- Project type compatibility (only if both configured and answered) ----
        ProjectType projectType = enumAnswer(answers, "projectType", ProjectType.class);
        if (projectType != null && !scheme.getEligibleProjectTypes().isEmpty()) {
            applicableWeight += RecommendationWeights.PROJECT_TYPE_WEIGHT;
            if (scheme.getEligibleProjectTypes().contains(projectType)) {
                earnedWeight += RecommendationWeights.PROJECT_TYPE_WEIGHT;
                reasons.add(reason(true, "Your project type matches the configured scheme category."));
            } else {
                hardMismatch = true;
                reasons.add(reason(false, "Your project type is not among this scheme's configured categories."));
            }
        }

        // ---- Education compatibility (soft — only if both configured and answered) ----
        EducationStatus educationStatus = enumAnswer(answers, "educationLevel", EducationStatus.class);
        if (educationStatus != null && !scheme.getEligibleEducationStatuses().isEmpty()) {
            applicableWeight += RecommendationWeights.EDUCATION_WEIGHT;
            if (scheme.getEligibleEducationStatuses().contains(educationStatus)) {
                earnedWeight += RecommendationWeights.EDUCATION_WEIGHT;
                reasons.add(reason(true, "Your education status matches this scheme's configured criteria."));
            } else {
                reasons.add(reason(false, "Your education status is not among this scheme's configured criteria."));
            }
        }

        // ---- Basic affordability signal (soft, always applicable) ----
        BigDecimal monthlyIncome = decimalAnswer(answers, "monthlyIncome");
        BigDecimal monthlyExpenses = decimalAnswer(answers, "monthlyExpenses");
        BigDecimal existingEmi = decimalAnswer(answers, "existingEmi");
        if (monthlyIncome != null && monthlyExpenses != null && existingEmi != null) {
            applicableWeight += RecommendationWeights.FINANCIAL_WEIGHT;
            BigDecimal monthlySurplus = monthlyIncome.subtract(monthlyExpenses).subtract(existingEmi);
            if (monthlySurplus.signum() >= 0) {
                earnedWeight += RecommendationWeights.FINANCIAL_WEIGHT;
                reasons.add(reason(true, "Your monthly income covers your monthly expenses and existing EMI (basic affordability check)."));
            } else {
                reasons.add(reason(false, "Your monthly expenses and existing EMI currently exceed your monthly income."));
            }
        }

        int matchScore = applicableWeight == 0 ? 0 : (int) Math.round(earnedWeight * 100.0 / applicableWeight);
        MatchStatus status = hardMismatch ? MatchStatus.NOT_MATCHED : MatchStatus.POTENTIALLY_ELIGIBLE;

        return SchemeRecommendationResponse.builder()
                .schemeId(scheme.getId())
                .schemeName(scheme.getSchemeName())
                .schemeType(scheme.getSchemeType())
                .description(scheme.getDescription())
                .interestRate(scheme.getInterestRate())
                .maxLoanAmount(scheme.getMaxLoanAmount())
                .moratoriumMonths(scheme.getMoratoriumMonths())
                .matchStatus(status)
                .matchScore(matchScore)
                .reasons(reasons)
                .build();
    }

    private BigDecimal decimalAnswer(Map<String, String> answers, String key) {
        String value = answers.get(key);
        if (value == null) {
            return null;
        }
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private <E extends Enum<E>> E enumAnswer(Map<String, String> answers, String key, Class<E> type) {
        String value = answers.get(key);
        if (value == null) {
            return null;
        }
        try {
            return Enum.valueOf(type, value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private SchemeRecommendationReason reason(boolean matched, String message) {
        return SchemeRecommendationReason.builder().matched(matched).message(message).build();
    }
}
