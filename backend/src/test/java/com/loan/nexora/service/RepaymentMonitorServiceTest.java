package com.loan.nexora.service;

import com.loan.nexora.entity.*;
import com.loan.nexora.repository.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class RepaymentMonitorServiceTest {

    @Test
    void reminderAndOverdueNotificationsAreNotDuplicated() {
        LoanAccountRepository accounts = mock(LoanAccountRepository.class);
        LoanInstallmentRepository installments = mock(LoanInstallmentRepository.class);
        NotificationService notifications = mock(NotificationService.class);
        RepaymentMonitorService monitor = new RepaymentMonitorService(accounts, installments, mock(LoanAccountEventRepository.class), notifications);
        org.springframework.test.util.ReflectionTestUtils.setField(monitor, "reminderDays", 3);

        User u = User.builder().id(1L).build();
        BigDecimal p = new BigDecimal("12000.00");
        LoanAccount acc = LoanAccount.builder().user(u).disbursedAmount(p).loanStatus(LoanAccountStatus.ACTIVE).build();
        LocalDate today = LocalDate.of(2026, 11, 1);
        var rows = AmortizationScheduleGenerator.generate(p, new BigDecimal("12"), 3,
                EmiCalculator.calculate(p, new BigDecimal("12"), 3).monthlyEmi(), today.plusDays(2));
        List<LoanInstallment> inst = rows.stream().map(r -> LoanInstallment.builder().installmentNumber(r.number())
                .dueDate(r.dueDate()).emiAmount(r.emi()).principalComponent(r.principal()).interestComponent(r.interest())
                .remainingPrincipal(r.remainingPrincipal()).build()).toList();
        when(accounts.findByLoanStatusIn(any())).thenReturn(List.of(acc));
        when(installments.findByLoanAccountOrderByInstallmentNumberAsc(acc)).thenReturn(inst);

        monitor.process(today);
        monitor.process(today); // second run must not duplicate the reminder
        verify(notifications, times(1)).notify(eq(u), eq(NotificationType.EMI_DUE), any(), any());

        monitor.process(today.plusDays(5)); // first installment now overdue
        monitor.process(today.plusDays(5));
        verify(notifications, times(1)).notify(eq(u), eq(NotificationType.EMI_OVERDUE), any(), any());
        org.junit.jupiter.api.Assertions.assertEquals(LoanAccountStatus.OVERDUE, acc.getLoanStatus());
    }
}
