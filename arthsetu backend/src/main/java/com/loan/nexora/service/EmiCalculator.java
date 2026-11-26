package com.loan.nexora.service;

import com.loan.nexora.exception.BadRequestException;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * EMI = P * r * (1+r)^n / ((1+r)^n - 1), r = annualRate% / 12 / 100.
 * Intermediate math at DECIMAL128; the EMI is rounded once to 2dp (HALF_UP) and
 * totals derive from that rounded EMI (EMI * n), so figures reconcile exactly.
 * Moratorium is deliberately NOT modelled: no configured rule says how interest
 * behaves during it.
 */
public final class EmiCalculator {

    public record Result(BigDecimal monthlyEmi, BigDecimal totalInterest, BigDecimal totalRepayment) {}

    private static final MathContext MC = MathContext.DECIMAL128;
    private static final BigDecimal MONTHLY_PERCENT_DIVISOR = BigDecimal.valueOf(1200);

    private EmiCalculator() {}

    public static Result calculate(BigDecimal principal, BigDecimal annualRatePercent, int tenureMonths) {
        if (principal == null || principal.signum() <= 0) {
            throw new BadRequestException("Loan amount must be greater than zero");
        }
        if (tenureMonths <= 0) {
            throw new BadRequestException("Tenure must be greater than zero months");
        }
        if (annualRatePercent == null || annualRatePercent.signum() < 0) {
            throw new BadRequestException("Interest rate is not configured correctly for this scheme");
        }

        BigDecimal emi;
        if (annualRatePercent.signum() == 0) {
            emi = principal.divide(BigDecimal.valueOf(tenureMonths), MC);
        } else {
            BigDecimal r = annualRatePercent.divide(MONTHLY_PERCENT_DIVISOR, MC);
            BigDecimal factor = BigDecimal.ONE.add(r).pow(tenureMonths, MC);
            emi = principal.multiply(r, MC).multiply(factor, MC)
                    .divide(factor.subtract(BigDecimal.ONE), MC);
        }
        emi = emi.setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalRepayment = emi.multiply(BigDecimal.valueOf(tenureMonths));
        BigDecimal totalInterest = totalRepayment.subtract(principal.setScale(2, RoundingMode.HALF_UP));
        return new Result(emi, totalInterest, totalRepayment);
    }
}
