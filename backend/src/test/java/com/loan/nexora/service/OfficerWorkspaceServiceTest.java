package com.loan.nexora.service;

import com.loan.nexora.dto.OfficerApplicationSummaryResponse;
import com.loan.nexora.entity.*;
import com.loan.nexora.exception.BadRequestException;
import com.loan.nexora.exception.ForbiddenException;
import com.loan.nexora.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class OfficerWorkspaceServiceTest {

    OfficerAccessService access = mock(OfficerAccessService.class);
    LoanApplicationRepository apps = mock(LoanApplicationRepository.class);
    LoanAccountRepository accounts = mock(LoanAccountRepository.class);
    DocumentVerificationRepository verifications = mock(DocumentVerificationRepository.class);
    ApplicationHistoryRepository history = mock(ApplicationHistoryRepository.class);
    OfficerWorkspaceService service;

    User user = User.builder().id(1L).fullName("Off").email("o@x.test").build();
    Institution inst = Institution.builder().id(1L).name("Bank").institutionType(InstitutionType.BANK).build();
    LoanOfficer officer = LoanOfficer.builder().id(9L).user(user).institution(inst).employeeId("E9").active(true).build();

    @BeforeEach
    void setUp() { service = new OfficerWorkspaceService(access, apps, accounts, verifications, history); }

    private LoanApplicationEntity app(long id) {
        return LoanApplicationEntity.builder().id(id).applicationNumber("A" + id).user(user).amountRequested(BigDecimal.TEN)
                .status(ApplicationStatus.APPROVED).assignedOfficer(officer).build();
    }

    @Test
    void adminHasNoOfficerProfileDashboardOrList() {
        when(access.currentOfficer()).thenReturn(null);
        assertThrows(BadRequestException.class, () -> service.profile());
        assertThrows(BadRequestException.class, () -> service.dashboard());
        assertThrows(BadRequestException.class, () -> service.myApplications(null, null, null, 0, 10));
        assertThrows(BadRequestException.class, () -> service.disbursementEligible());
    }

    @Test
    void nonOfficerGets403FromSecurityContextLookup() {
        when(access.currentOfficer()).thenThrow(new ForbiddenException("Your account is not an active loan officer"));
        assertThrows(ForbiddenException.class, () -> service.profile());
    }

    @Test
    void profileComesFromSecurityContextOfficer() {
        when(access.currentOfficer()).thenReturn(officer);
        var p = service.profile();
        assertEquals("E9", p.getEmployeeId());
        assertEquals("Off", p.getFullName());
        assertTrue(p.isActive());
        assertEquals("Bank", p.getInstitution().getName());
    }

    @Test
    void dashboardWithNoApplicationsIsAllZeros() {
        when(access.currentOfficer()).thenReturn(officer);
        when(apps.findAll(any(Specification.class), any(Sort.class))).thenReturn(List.of());
        var d = service.dashboard();
        assertEquals(0, d.getAssignedApplications());
        assertEquals(0, d.getAwaitingDisbursement());
        assertEquals(0, d.getDisbursed());
        assertEquals(0, d.getPendingDocumentVerifications());
    }

    @Test
    void eligibleListExcludesAlreadyDisbursedApplications() {
        when(access.currentOfficer()).thenReturn(officer);
        LoanApplicationEntity open = app(1), done = app(2);
        when(apps.findAll(any(Specification.class), any(Sort.class))).thenReturn(List.of(open, done));
        when(accounts.existsByLoanApplication(open)).thenReturn(false);
        when(accounts.existsByLoanApplication(done)).thenReturn(true);
        List<OfficerApplicationSummaryResponse> r = service.disbursementEligible();
        assertEquals(1, r.size());
        assertEquals("A1", r.get(0).getApplicationNumber());
    }

    @Test
    void reviewHistoryUsesViewAuthorization() {
        when(access.forView(5L)).thenThrow(new ForbiddenException("This application is assigned to another officer"));
        assertThrows(ForbiddenException.class, () -> service.reviewHistory(5L));
    }
}
