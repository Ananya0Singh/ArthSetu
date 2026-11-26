package com.loan.nexora.service;

import com.loan.nexora.entity.*;
import com.loan.nexora.repository.LoanAccountEventRepository;
import com.loan.nexora.repository.LoanAccountRepository;
import com.loan.nexora.repository.LoanInstallmentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

/**
 * Daily prototype job: in-app EMI reminders and overdue detection. Each reminder is sent once per
 * installment (reminderSentAt) and each installment becomes OVERDUE once, so reruns never duplicate
 * notifications. It never touches the application status and never rejects anything.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RepaymentMonitorService {

    private final LoanAccountRepository loanAccountRepository;
    private final LoanInstallmentRepository installmentRepository;
    private final LoanAccountEventRepository eventRepository;
    private final NotificationService notificationService;

    @Value("${app.repayment.reminder-days:3}")
    private int reminderDays;

    @Scheduled(cron = "${app.repayment.monitor-cron:0 0 8 * * *}")
    public void runDaily() {
        try {
            process(LocalDate.now());
        } catch (Exception e) {
            log.warn("Repayment monitor failed: {}", e.getClass().getSimpleName());
        }
    }

    @Transactional
    public void process(LocalDate today) {
        List<LoanAccount> accounts = loanAccountRepository.findByLoanStatusIn(
                EnumSet.of(LoanAccountStatus.ACTIVE, LoanAccountStatus.PARTIALLY_PAID, LoanAccountStatus.OVERDUE));
        for (LoanAccount account : accounts) {
            List<LoanInstallment> installments = installmentRepository.findByLoanAccountOrderByInstallmentNumberAsc(account);

            for (LoanInstallment i : RepaymentAllocator.markOverdue(installments, today)) {
                notificationService.notify(account.getUser(), NotificationType.EMI_OVERDUE, "EMI overdue",
                        "Your EMI of " + LoanAccountService.money(RepaymentAllocator.due(i)) + " due on " + i.getDueDate() + " is overdue.");
                eventRepository.save(LoanAccountEvent.builder().loanAccount(account).eventType("EMI_OVERDUE")
                        .description("Installment " + i.getInstallmentNumber() + " overdue").build());
            }

            Optional<LoanInstallment> next = installments.stream()
                    .filter(i -> RepaymentAllocator.due(i).signum() > 0 && i.getStatus() != InstallmentStatus.OVERDUE)
                    .findFirst();
            next.ifPresent(i -> {
                long days = java.time.temporal.ChronoUnit.DAYS.between(today, i.getDueDate());
                if (days >= 0 && days <= reminderDays && i.getReminderSentAt() == null) {
                    notificationService.notify(account.getUser(), NotificationType.EMI_DUE, "EMI due soon",
                            "Your EMI of " + LoanAccountService.money(RepaymentAllocator.due(i)) + " is due on " + i.getDueDate() + ".");
                    i.setReminderSentAt(LocalDateTime.now());
                }
            });

            installmentRepository.saveAll(installments);
            RepaymentAllocator.refresh(account, installments);
            loanAccountRepository.save(account);
        }
    }
}
