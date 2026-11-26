package com.loan.nexora.service;

import com.loan.nexora.dto.RecordRepaymentRequest;
import com.loan.nexora.entity.*;
import com.loan.nexora.exception.BadRequestException;
import com.loan.nexora.exception.ResourceNotFoundException;
import com.loan.nexora.repository.*;
import com.loan.nexora.security.AuthenticatedUserProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class LoanAccountServiceTest {

    LoanApplicationRepository appRepo = mock(LoanApplicationRepository.class);
    LoanCalculationRepository calcRepo = mock(LoanCalculationRepository.class);
    QuestionnaireAnswerRepository answerRepo = mock(QuestionnaireAnswerRepository.class);
    LoanAccountRepository accountRepo = mock(LoanAccountRepository.class);
    LoanInstallmentRepository installmentRepo = mock(LoanInstallmentRepository.class);
    RepaymentRepository repaymentRepo = mock(RepaymentRepository.class);
    LoanAccountEventRepository eventRepo = mock(LoanAccountEventRepository.class);
    ApplicationHistoryService history = mock(ApplicationHistoryService.class);
    NotificationService notifications = mock(NotificationService.class);
    AuthenticatedUserProvider userProvider = mock(AuthenticatedUserProvider.class);
    OfficerAccessService officerAccess = mock(OfficerAccessService.class);
    LoanAccountService service;

    User alice = User.builder().id(1L).fullName("Alice").build();
    User bob = User.builder().id(2L).fullName("Bob").build();

    @BeforeEach
    void setUp() {
        service = new LoanAccountService(appRepo, calcRepo, answerRepo, accountRepo, installmentRepo, repaymentRepo,
                eventRepo, history, notifications, userProvider, officerAccess);
        when(repaymentRepo.save(any(Repayment.class))).thenAnswer(i -> i.getArgument(0));
    }

    private LoanAccount account(LoanAccountStatus status) {
        return account(status, LocalDate.now()); // first installment due today -> payable
    }

    private LoanAccount account(LoanAccountStatus status, LocalDate firstDue) {
        BigDecimal p = new BigDecimal("12000.00");
        EmiCalculator.Result emi = EmiCalculator.calculate(p, new BigDecimal("12"), 6);
        LoanAccount acc = LoanAccount.builder().id(7L).user(alice).disbursedAmount(p).approvedAmount(p)
                .emiAmount(emi.monthlyEmi()).loanStatus(status).build();
        List<LoanInstallment> inst = AmortizationScheduleGenerator.generate(p, new BigDecimal("12"), 6, emi.monthlyEmi(),
                firstDue).stream().map(r -> LoanInstallment.builder().installmentNumber(r.number())
                .dueDate(r.dueDate()).emiAmount(r.emi()).principalComponent(r.principal()).interestComponent(r.interest())
                .remainingPrincipal(r.remainingPrincipal()).build()).toList();
        when(installmentRepo.findByLoanAccountOrderByInstallmentNumberAsc(acc)).thenReturn(inst);
        when(accountRepo.findByIdAndUser(7L, alice)).thenReturn(Optional.of(acc));
        return acc;
    }

    private RecordRepaymentRequest pay(String amount) {
        RecordRepaymentRequest r = new RecordRepaymentRequest();
        r.setAmount(new BigDecimal(amount));
        return r;
    }

    @Test
    void paymentUpdatesBalancesAndCreatesNotification() {
        LoanAccount acc = account(LoanAccountStatus.ACTIVE);
        when(userProvider.getCurrentUser()).thenReturn(alice);

        var res = service.recordRepayment(7L, pay(acc.getEmiAmount().toPlainString()));

        assertEquals(0, acc.getEmiAmount().compareTo(res.getAmount()));
        assertEquals(0, acc.getEmiAmount().compareTo(acc.getTotalAmountRepaid()));
        assertTrue(acc.getOutstandingPrincipal().compareTo(acc.getDisbursedAmount()) < 0);
        verify(notifications).notify(eq(alice), eq(NotificationType.PAYMENT_RECEIVED), any(), any());
    }

    @Test
    void cannotPayCompletedLoan() {
        account(LoanAccountStatus.COMPLETED);
        when(userProvider.getCurrentUser()).thenReturn(alice);
        assertThrows(BadRequestException.class, () -> service.recordRepayment(7L, pay("100")));
    }

    @Test
    void customerCannotAccessAnotherCustomersLoan() {
        account(LoanAccountStatus.ACTIVE);
        when(userProvider.getCurrentUser()).thenReturn(bob); // Bob is not the owner
        assertThrows(ResourceNotFoundException.class, () -> service.getMyLoan(7L));
        assertThrows(ResourceNotFoundException.class, () -> service.getMySchedule(7L));
        assertThrows(ResourceNotFoundException.class, () -> service.getMyRepayments(7L));
        assertThrows(ResourceNotFoundException.class, () -> service.recordRepayment(7L, pay("100")));
    }

    @Test
    void finalPaymentCompletesLoan() {
        LoanAccount acc = account(LoanAccountStatus.ACTIVE, LocalDate.now().minusMonths(10)); // every installment due
        when(userProvider.getCurrentUser()).thenReturn(alice);
        BigDecimal all = RepaymentAllocator.totalDue(installmentRepo.findByLoanAccountOrderByInstallmentNumberAsc(acc));
        service.recordRepayment(7L, pay(all.toPlainString()));
        assertEquals(LoanAccountStatus.COMPLETED, acc.getLoanStatus());
        assertEquals(0, acc.getOutstandingPrincipal().signum());
    }

    @Test
    void futureInstallmentCannotBePaid() {
        account(LoanAccountStatus.ACTIVE, LocalDate.now().plusDays(10));
        when(userProvider.getCurrentUser()).thenReturn(alice);
        assertThrows(BadRequestException.class, () -> service.recordRepayment(7L, pay("100")));
    }

    @Test
    void partialRepaymentMarksLoanPartiallyPaid() {
        LoanAccount acc = account(LoanAccountStatus.ACTIVE);
        when(userProvider.getCurrentUser()).thenReturn(alice);
        service.recordRepayment(7L, pay("50.00"));
        assertEquals(LoanAccountStatus.PARTIALLY_PAID, acc.getLoanStatus());
        assertEquals(0, new BigDecimal("50.00").compareTo(acc.getTotalAmountRepaid()));
    }

    @Test
    void overdueLoanCanBePaidAndPaymentOverCurrentlyDueIsRejected() {
        LoanAccount acc = account(LoanAccountStatus.ACTIVE, LocalDate.now().minusDays(3)); // installment 1 overdue
        when(userProvider.getCurrentUser()).thenReturn(alice);
        BigDecimal emi = acc.getEmiAmount();
        assertThrows(BadRequestException.class, () -> service.recordRepayment(7L, pay(emi.add(BigDecimal.ONE).toPlainString())));
        service.recordRepayment(7L, pay(emi.toPlainString()));
        assertEquals(0, emi.compareTo(acc.getTotalAmountRepaid()));
    }

    @Test
    void invalidAmountsAreRejected() {
        account(LoanAccountStatus.ACTIVE);
        when(userProvider.getCurrentUser()).thenReturn(alice);
        assertThrows(BadRequestException.class, () -> service.recordRepayment(7L, pay("0")));
        assertThrows(BadRequestException.class, () -> service.recordRepayment(7L, pay("10.123")));
    }
}
