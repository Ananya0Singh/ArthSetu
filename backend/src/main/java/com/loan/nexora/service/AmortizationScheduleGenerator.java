package com.loan.nexora.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Standard reducing-balance amortization. The EMI itself always comes from the existing
 * {@link EmiCalculator}; this class only splits each EMI into interest/principal.
 * The final installment clears the exact remaining balance, so rounding can never leave a
 * negative (or tiny positive) outstanding principal.
 */
public final class AmortizationScheduleGenerator {

    private AmortizationScheduleGenerator() {}

    public record Row(int number, LocalDate dueDate, BigDecimal emi, BigDecimal principal,
                      BigDecimal interest, BigDecimal remainingPrincipal) {}

    public static List<Row> generate(BigDecimal principal, BigDecimal annualRatePercent, int tenureMonths,
                                     BigDecimal emi, LocalDate firstDueDate) {
        BigDecimal monthlyRate = annualRatePercent.divide(BigDecimal.valueOf(1200), java.math.MathContext.DECIMAL128);
        BigDecimal balance = principal.setScale(2, RoundingMode.HALF_UP);
        List<Row> rows = new ArrayList<>();
        for (int i = 1; i <= tenureMonths; i++) {
            BigDecimal interest = balance.multiply(monthlyRate).setScale(2, RoundingMode.HALF_UP);
            BigDecimal principalPart;
            BigDecimal rowEmi;
            if (i == tenureMonths) {
                principalPart = balance;                       // clear the balance exactly
                rowEmi = principalPart.add(interest);
            } else {
                principalPart = emi.subtract(interest);
                if (principalPart.signum() < 0) principalPart = BigDecimal.ZERO;
                if (principalPart.compareTo(balance) > 0) principalPart = balance;
                rowEmi = principalPart.add(interest);
            }
            balance = balance.subtract(principalPart);
            rows.add(new Row(i, firstDueDate.plusMonths(i - 1L), rowEmi, principalPart, interest, balance));
        }
        return rows;
    }
}
