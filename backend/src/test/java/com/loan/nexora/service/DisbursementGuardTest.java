package com.loan.nexora.service;

import com.loan.nexora.dto.DisburseRequest;
import com.loan.nexora.entity.*;
import com.loan.nexora.exception.BadRequestException;
import com.loan.nexora.repository.*;
import com.loan.nexora.security.AuthenticatedUserProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Disbursement guards: approval is not disbursement; no duplicate loan account; customer acceptance required. */
class DisbursementGuardTest {

    LoanApplicationRepository apps = mock(LoanApplicationRepository.class);
    LoanAccountRepository accounts = mock(LoanAccountRepository.class);
    OfficerAccessService access = mock(OfficerAccessService.class);
    LoanAccountService service;

    @BeforeEach
    void setUp() {
        service = new LoanAccountService(apps, mock(LoanCalculationRepository.class), mock(QuestionnaireAnswerRepository.class),
                accounts, mock(LoanInstallmentRepository.class), mock(RepaymentRepository.class), mock(LoanAccountEventRepository.class),
                mock(ApplicationHistoryService.class), mock(NotificationService.class), mock(AuthenticatedUserProvider.class), access);
    }

    private LoanApplicationEntity app(ApplicationStatus status, boolean accepted) {
        LoanApplicationEntity a = LoanApplicationEntity.builder().id(1L).status(status)
                .loanScheme(LoanScheme.builder().id(1L).build()).approvedAmount(new BigDecimal("50000.00"))
                .loanAcceptedAt(accepted ? LocalDateTime.now() : null).build();
        when(access.forAction(1L)).thenReturn(a);
        return a;
    }

    @Test
    void underReviewApplicationCannotBeDisbursed() {
        app(ApplicationStatus.UNDER_REVIEW, true);
        assertThrows(BadRequestException.class, () -> service.disburse(1L, new DisburseRequest()));
        verify(accounts, never()).save(any());
    }

    @Test
    void secondDisbursementIsRefusedWhenAccountExists() {
        LoanApplicationEntity a = app(ApplicationStatus.APPROVED, true);
        when(accounts.findByLoanApplication(a)).thenReturn(Optional.of(new LoanAccount()));
        assertThrows(BadRequestException.class, () -> service.disburse(1L, new DisburseRequest()));
        verify(accounts, never()).save(any());
    }

    @Test
    void unacceptedOfferCannotBeDisbursed() {
        LoanApplicationEntity a = app(ApplicationStatus.APPROVED, false);
        when(accounts.findByLoanApplication(a)).thenReturn(Optional.empty());
        assertThrows(BadRequestException.class, () -> service.disburse(1L, new DisburseRequest()));
        verify(accounts, never()).save(any());
    }
}
