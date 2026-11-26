package com.loan.nexora.service;

import com.loan.nexora.entity.*;
import com.loan.nexora.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LoanTrackingLogicTest {

    private static final BigDecimal P = new BigDecimal("100000.00");
    private static final BigDecimal RATE = new BigDecimal("12");
    private static final int N = 12;
    private static final LocalDate START = LocalDate.of(2026, 11, 1);
    private static final LocalDate LATE = START.plusMonths(N); // every installment is due by then

    private record Fixture(LoanAccount account, List<LoanInstallment> installments) {}

    private Fixture fixture() {
        EmiCalculator.Result emi = EmiCalculator.calculate(P, RATE, N);
        List<AmortizationScheduleGenerator.Row> rows = AmortizationScheduleGenerator.generate(P, RATE, N, emi.monthlyEmi(), START);
        LoanAccount acc = LoanAccount.builder().disbursedAmount(P).emiAmount(emi.monthlyEmi()).build();
        List<LoanInstallment> inst = rows.stream().map(r -> LoanInstallment.builder().installmentNumber(r.number())
                .dueDate(r.dueDate()).emiAmount(r.emi()).principalComponent(r.principal())
                .interestComponent(r.interest()).remainingPrincipal(r.remainingPrincipal()).build()).toList();
        RepaymentAllocator.refresh(acc, inst);
        return new Fixture(acc, inst);
    }

    @Test
    void emiUsesExistingCalculator() {
        // 100000 @ 12% for 12 months -> EMI 8884.88
        assertEquals(new BigDecimal("8884.88"), EmiCalculator.calculate(P, RATE, N).monthlyEmi());
    }

    @Test
    void scheduleAmortizesToExactlyZero() {
        var rows = AmortizationScheduleGenerator.generate(P, RATE, N, EmiCalculator.calculate(P, RATE, N).monthlyEmi(), START);
        assertEquals(N, rows.size());
        assertEquals(0, rows.get(N - 1).remainingPrincipal().signum());
        rows.forEach(r -> assertTrue(r.remainingPrincipal().signum() >= 0));
        assertEquals(0, P.compareTo(rows.stream().map(AmortizationScheduleGenerator.Row::principal).reduce(BigDecimal.ZERO, BigDecimal::add)));
        // first month interest = 100000 * 1% = 1000.00
        assertEquals(new BigDecimal("1000.00"), rows.get(0).interest());
        assertEquals(START.plusMonths(1), rows.get(1).dueDate());
    }

    @Test
    void zeroInterestSchedule() {
        var rows = AmortizationScheduleGenerator.generate(P, BigDecimal.ZERO, 10, EmiCalculator.calculate(P, BigDecimal.ZERO, 10).monthlyEmi(), START);
        assertEquals(0, rows.get(9).remainingPrincipal().signum());
    }

    @Test
    void paymentIsSplitInterestFirstThenPrincipal() {
        Fixture f = fixture();
        var alloc = RepaymentAllocator.allocate(f.installments(), f.installments().get(0).getEmiAmount(), START);
        assertEquals(f.installments().get(0).getInterestComponent(), alloc.interest());
        assertEquals(f.installments().get(0).getPrincipalComponent(), alloc.principal());
        RepaymentAllocator.refresh(f.account(), f.installments());
        assertEquals(P.subtract(alloc.principal()), f.account().getOutstandingPrincipal());
        assertEquals(START.plusMonths(1), f.account().getNextEmiDate());
        assertEquals(LoanAccountStatus.ACTIVE, f.account().getLoanStatus());
    }

    @Test
    void partialRepaymentKeepsInstallmentOpen() {
        Fixture f = fixture();
        var alloc = RepaymentAllocator.allocate(f.installments(), new BigDecimal("500.00"), START); // less than the 1000 interest
        assertEquals(new BigDecimal("500.00"), alloc.interest());
        assertEquals(0, alloc.principal().signum());
        assertEquals(InstallmentStatus.PARTIALLY_PAID, f.installments().get(0).getStatus());
        RepaymentAllocator.refresh(f.account(), f.installments());
        assertEquals(LoanAccountStatus.PARTIALLY_PAID, f.account().getLoanStatus());
        assertEquals(START, f.account().getNextEmiDate());
        assertEquals(P, f.account().getOutstandingPrincipal());
    }

    @Test
    void fullRepaymentCompletesLoanWithoutNegativeBalance() {
        Fixture f = fixture();
        RepaymentAllocator.allocate(f.installments(), RepaymentAllocator.totalDue(f.installments()), LATE);
        RepaymentAllocator.refresh(f.account(), f.installments());
        assertEquals(LoanAccountStatus.COMPLETED, f.account().getLoanStatus());
        assertEquals(0, f.account().getOutstandingPrincipal().signum());
        assertEquals(0, f.account().getRemainingAmount().signum());
        assertNull(f.account().getNextEmiDate());
    }

    @Test
    void overpaymentAndZeroAreRejected() {
        Fixture f = fixture();
        BigDecimal due = RepaymentAllocator.totalDue(f.installments());
        assertThrows(BadRequestException.class, () -> RepaymentAllocator.allocate(f.installments(), due.add(new BigDecimal("0.01")), LATE));
        assertThrows(BadRequestException.class, () -> RepaymentAllocator.allocate(f.installments(), BigDecimal.ZERO, LATE));
    }

    @Test
    void unpaidPastDueInstallmentBecomesOverdue() {
        Fixture f = fixture();
        var newly = RepaymentAllocator.markOverdue(f.installments(), START.plusDays(5));
        assertEquals(1, newly.size());
        RepaymentAllocator.refresh(f.account(), f.installments());
        assertEquals(LoanAccountStatus.OVERDUE, f.account().getLoanStatus());
        assertTrue(RepaymentAllocator.markOverdue(f.installments(), START.plusDays(6)).isEmpty()); // flagged only once
    }

    @Test
    void disbursementCannotExceedApproved() {
        assertThrows(BadRequestException.class, () -> LoanAccountService.validateDisbursement(new BigDecimal("1000"), new BigDecimal("1000.01")));
        assertThrows(BadRequestException.class, () -> LoanAccountService.validateDisbursement(new BigDecimal("1000"), BigDecimal.ZERO));
        assertDoesNotThrow(() -> LoanAccountService.validateDisbursement(new BigDecimal("1000"), new BigDecimal("1000")));
    }

    @Test
    void futureInstallmentCannotBePaid() {
        Fixture f = fixture();
        BigDecimal emi = f.installments().get(0).getEmiAmount();
        // only installment 1 is due on START: paying more than its EMI would reach into the future
        assertThrows(BadRequestException.class, () -> RepaymentAllocator.allocate(f.installments(), emi.add(new BigDecimal("0.01")), START));
        // nothing is due the day before the first due date
        assertThrows(BadRequestException.class, () -> RepaymentAllocator.allocate(f.installments(), emi, START.minusDays(1)));
        assertEquals(0, RepaymentAllocator.totalDue(f.installments()).compareTo(
                f.installments().stream().map(RepaymentAllocator::due).reduce(BigDecimal.ZERO, BigDecimal::add)));
    }

    @Test
    void overdueInstallmentsCanBePaidTogether() {
        Fixture f = fixture();
        RepaymentAllocator.markOverdue(f.installments(), START.plusMonths(2).plusDays(1));
        BigDecimal twoEmis = f.installments().get(0).getEmiAmount().add(f.installments().get(1).getEmiAmount());
        var alloc = RepaymentAllocator.allocate(f.installments(), twoEmis, START.plusMonths(2).plusDays(1));
        assertEquals(0, alloc.principal().add(alloc.interest()).compareTo(twoEmis));
        assertEquals(InstallmentStatus.PAID, f.installments().get(1).getStatus());
        assertEquals(InstallmentStatus.OVERDUE, f.installments().get(2).getStatus() == InstallmentStatus.OVERDUE
                ? InstallmentStatus.OVERDUE : f.installments().get(2).getStatus()); // third (due START+2m) may be overdue, never paid
        assertNotEquals(InstallmentStatus.PAID, f.installments().get(2).getStatus());
    }

    @Test
    void futureInstallmentsAreNeverOverdue() {
        Fixture f = fixture();
        RepaymentAllocator.markOverdue(f.installments(), START.plusDays(5));
        assertEquals(InstallmentStatus.OVERDUE, f.installments().get(0).getStatus());
        f.installments().stream().skip(1).forEach(i -> assertNotEquals(InstallmentStatus.OVERDUE, i.getStatus()));
    }
}
