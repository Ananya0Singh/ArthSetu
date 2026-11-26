package com.loan.nexora.service;

import com.loan.nexora.entity.InstallmentStatus;
import com.loan.nexora.entity.LoanAccount;
import com.loan.nexora.entity.LoanAccountStatus;
import com.loan.nexora.entity.LoanInstallment;
import com.loan.nexora.exception.BadRequestException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure repayment logic (no I/O): applies a simulated payment to the schedule and recomputes the loan
 * account aggregates. A payment is NEVER subtracted blindly from principal: for each installment,
 * interest is cleared first, then principal. Only installments that are due or overdue on the payment date
 * can be paid; prepayment/re-amortization is intentionally not supported in this prototype.
 */
public final class RepaymentAllocator {

    private RepaymentAllocator() {}

    public record Allocation(BigDecimal principal, BigDecimal interest, LocalDate firstDueDate,
                             InstallmentStatus lastStatus, List<LoanInstallment> touched) {}

    static BigDecimal due(LoanInstallment i) {
        return i.getEmiAmount().subtract(i.getPaidPrincipal()).subtract(i.getPaidInterest());
    }

    /** Installments payable on {@code date}: due date reached (due today or earlier) and not yet fully paid. */
    public static boolean payable(LoanInstallment i, LocalDate date) {
        return due(i).signum() > 0 && !i.getDueDate().isAfter(date);
    }

    /** Amount currently payable (due + overdue installments only). Future installments are excluded. */
    public static BigDecimal payableNow(List<LoanInstallment> installments, LocalDate date) {
        return installments.stream().filter(i -> payable(i, date)).map(RepaymentAllocator::due)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Total still owed across all installments. */
    public static BigDecimal totalDue(List<LoanInstallment> installments) {
        return installments.stream().map(RepaymentAllocator::due).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public static Allocation allocate(List<LoanInstallment> installments, BigDecimal amount, LocalDate paymentDate) {
        if (amount == null || amount.signum() <= 0) throw new BadRequestException("Repayment amount must be greater than zero");
        if (totalDue(installments).signum() <= 0) throw new BadRequestException("This loan has no outstanding amount");
        BigDecimal payableNow = payableNow(installments, paymentDate);
        if (payableNow.signum() <= 0) {
            throw new BadRequestException("No installment is due yet; future installments cannot be paid in advance");
        }
        if (amount.compareTo(payableNow) > 0) {
            throw new BadRequestException("Repayment amount exceeds the amount currently due (" + payableNow.toPlainString()
                    + "). Future installments cannot be prepaid");
        }

        BigDecimal left = amount;
        BigDecimal principalPaid = BigDecimal.ZERO, interestPaid = BigDecimal.ZERO;
        LocalDate firstDue = null;
        InstallmentStatus lastStatus = null;
        List<LoanInstallment> touched = new ArrayList<>();

        for (LoanInstallment i : installments) {
            if (left.signum() <= 0) break;
            if (!payable(i, paymentDate)) continue;
            if (firstDue == null) firstDue = i.getDueDate();

            BigDecimal interestDue = i.getInterestComponent().subtract(i.getPaidInterest());
            BigDecimal toInterest = left.min(interestDue.max(BigDecimal.ZERO));
            left = left.subtract(toInterest);
            BigDecimal principalDue = i.getPrincipalComponent().subtract(i.getPaidPrincipal());
            BigDecimal toPrincipal = left.min(principalDue.max(BigDecimal.ZERO));
            left = left.subtract(toPrincipal);

            i.setPaidInterest(i.getPaidInterest().add(toInterest));
            i.setPaidPrincipal(i.getPaidPrincipal().add(toPrincipal));
            interestPaid = interestPaid.add(toInterest);
            principalPaid = principalPaid.add(toPrincipal);

            if (due(i).signum() <= 0) {
                i.setStatus(InstallmentStatus.PAID);
                i.setPaidDate(paymentDate);
            } else if (i.getStatus() != InstallmentStatus.OVERDUE) {
                i.setStatus(InstallmentStatus.PARTIALLY_PAID);
            }
            lastStatus = i.getStatus() == InstallmentStatus.PAID ? InstallmentStatus.PAID : InstallmentStatus.PARTIALLY_PAID;
            touched.add(i);
        }
        return new Allocation(principalPaid, interestPaid, firstDue, lastStatus, touched);
    }

    /** Marks unpaid installments past their due date as OVERDUE. Returns those newly flagged. */
    public static List<LoanInstallment> markOverdue(List<LoanInstallment> installments, LocalDate today) {
        List<LoanInstallment> newly = new ArrayList<>();
        for (LoanInstallment i : installments) {
            if (due(i).signum() > 0 && i.getDueDate().isBefore(today) && i.getStatus() != InstallmentStatus.OVERDUE) {
                i.setStatus(InstallmentStatus.OVERDUE);
                newly.add(i);
            }
        }
        return newly;
    }

    /** Recomputes outstanding principal, repaid/remaining totals, next EMI date and loan status. */
    public static void refresh(LoanAccount account, List<LoanInstallment> installments) {
        BigDecimal paid = BigDecimal.ZERO, paidPrincipal = BigDecimal.ZERO;
        boolean anyOverdue = false, anyPartial = false;
        LocalDate next = null;
        for (LoanInstallment i : installments) {
            paid = paid.add(i.getPaidPrincipal()).add(i.getPaidInterest());
            paidPrincipal = paidPrincipal.add(i.getPaidPrincipal());
            if (due(i).signum() > 0) {
                if (next == null) next = i.getDueDate();
                if (i.getStatus() == InstallmentStatus.OVERDUE) anyOverdue = true;
                if (i.getPaidPrincipal().add(i.getPaidInterest()).signum() > 0) anyPartial = true;
            }
        }
        BigDecimal outstanding = account.getDisbursedAmount().subtract(paidPrincipal).max(BigDecimal.ZERO);
        BigDecimal remaining = totalDue(installments).max(BigDecimal.ZERO);
        boolean done = remaining.signum() <= 0 || outstanding.signum() <= 0 && next == null;

        account.setTotalAmountRepaid(paid);
        if (done) {
            account.setOutstandingPrincipal(BigDecimal.ZERO.setScale(2));
            account.setRemainingAmount(BigDecimal.ZERO.setScale(2));
            account.setNextEmiDate(null);
            account.setLoanStatus(LoanAccountStatus.COMPLETED);
        } else {
            account.setOutstandingPrincipal(outstanding);
            account.setRemainingAmount(remaining);
            account.setNextEmiDate(next);
            account.setLoanStatus(anyOverdue ? LoanAccountStatus.OVERDUE
                    : anyPartial ? LoanAccountStatus.PARTIALLY_PAID : LoanAccountStatus.ACTIVE);
        }
    }
}
