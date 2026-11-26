package com.loan.nexora.service;

import com.loan.nexora.dto.ApprovalRequest;
import com.loan.nexora.entity.*;
import com.loan.nexora.exception.BadRequestException;
import com.loan.nexora.repository.*;
import com.loan.nexora.security.AuthenticatedUserProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class OfficerApprovalTest {

    LoanApplicationRepository apps = mock(LoanApplicationRepository.class);
    ApplicationDocumentGate gate = mock(ApplicationDocumentGate.class);
    OfficerAccessService access = mock(OfficerAccessService.class);
    ApplicationHistoryService history = mock(ApplicationHistoryService.class);
    NotificationService notifications = mock(NotificationService.class);
    AuthenticatedUserProvider users = mock(AuthenticatedUserProvider.class);
    OfficerApplicationService service;
    LoanApplicationEntity app;

    @BeforeEach
    void setUp() {
        service = new OfficerApplicationService(apps, mock(LoanOfficerRepository.class), history,
                mock(ApplicationHistoryRepository.class), mock(QuestionnaireAnswerRepository.class),
                mock(DocumentRepository.class), mock(DocumentVerificationRepository.class),
                mock(LoanCalculationRepository.class), users, notifications, access, gate);
        User customer = User.builder().id(1L).fullName("Cust").build();
        app = LoanApplicationEntity.builder().id(9L).user(customer).amountRequested(new BigDecimal("800000.00"))
                .status(ApplicationStatus.UNDER_REVIEW).build();
        when(access.forAction(9L)).thenReturn(app);
        when(users.getCurrentUser()).thenReturn(User.builder().id(2L).build());
        when(apps.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private ApprovalRequest req(String amount) {
        ApprovalRequest r = new ApprovalRequest();
        if (amount != null) r.setApprovedAmount(new BigDecimal(amount));
        return r;
    }

    @Test
    void approvedAmountIsStoredSeparatelyFromRequested() {
        var res = service.approve(9L, req("600000"));
        assertEquals(0, new BigDecimal("600000").compareTo(res.getApprovedAmount()));
        assertEquals(0, new BigDecimal("800000").compareTo(res.getAmountRequested()));
        verify(gate).requireMandatoryOfficerVerified(app);
    }

    @Test
    void approvedAmountDefaultsToRequestedWhenOmitted() {
        assertEquals(0, new BigDecimal("800000").compareTo(service.approve(9L, req(null)).getApprovedAmount()));
    }

    @Test
    void approvedAmountCannotExceedRequestedOrBeNonPositive() {
        assertThrows(BadRequestException.class, () -> service.approve(9L, req("800000.01")));
        assertThrows(BadRequestException.class, () -> service.approve(9L, req("0")));
        verify(history, never()).transition(any(), eq(ApplicationStatus.APPROVED), any(), any(), any());
    }

    @Test
    void unverifiedDocumentsBlockApproval() {
        doThrow(new BadRequestException("Cannot approve: mandatory documents not verified")).when(gate).requireMandatoryOfficerVerified(app);
        assertThrows(BadRequestException.class, () -> service.approve(9L, req("100000")));
        assertNull(app.getApprovedAmount());
    }

    @Test
    void onlyApplicationsUnderReviewCanBeApproved() {
        app.setStatus(ApplicationStatus.SUBMITTED);
        assertThrows(BadRequestException.class, () -> service.approve(9L, req("100000")));
    }
}
