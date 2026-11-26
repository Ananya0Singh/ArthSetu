package com.loan.nexora.service;

import com.loan.nexora.dto.*;
import com.loan.nexora.entity.*;
import com.loan.nexora.exception.BadRequestException;
import com.loan.nexora.exception.DuplicateResourceException;
import com.loan.nexora.exception.ResourceNotFoundException;
import com.loan.nexora.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AdminOperationsServiceTest {

    UserRepository users = mock(UserRepository.class);
    LoanApplicationRepository apps = mock(LoanApplicationRepository.class);
    LoanSchemeRepository schemes = mock(LoanSchemeRepository.class);
    LoanOfficerRepository officers = mock(LoanOfficerRepository.class);
    InstitutionRepository institutions = mock(InstitutionRepository.class);
    DocumentVerificationRepository verifications = mock(DocumentVerificationRepository.class);
    ApplicationHistoryRepository history = mock(ApplicationHistoryRepository.class);
    AdminWorkspaceService workspace = mock(AdminWorkspaceService.class);
    AdminAuditService audit = mock(AdminAuditService.class);
    PasswordEncoder encoder = new BCryptPasswordEncoder();
    AdminOperationsService service;

    Institution inst = Institution.builder().id(3L).name("Demo Bank").institutionType(InstitutionType.BANK).active(true).build();

    @BeforeEach
    void setUp() {
        service = new AdminOperationsService(users, apps, schemes, officers, institutions, verifications, history, workspace, audit, encoder);
    }

    private CreateOfficerRequest req() {
        return new CreateOfficerRequest("Ravi Kumar", "Ravi@Bank.test", "9876543210", "Str0ngPass!", "emp-77", "Officer", 3L, LocalDate.of(1990, 1, 1));
    }

    @Test
    void dashboardOnEmptyDatabaseIsAllZeros() {
        when(workspace.recentActivity()).thenReturn(List.of());
        AdminDashboardResponse d = service.dashboard();
        assertEquals(0, d.getTotalApplicants());
        assertEquals(0, d.getTotalApplications());
        assertEquals(0, d.getAwaitingReview());
        assertEquals(0, d.getPendingDocumentVerifications());
        assertEquals(0, d.getActiveOfficers());
        assertTrue(d.getRecentActivity().isEmpty());
    }

    @Test
    void dashboardReportsCountsFromRepositories() {
        when(workspace.recentActivity()).thenReturn(List.of());
        when(users.countByRole(Role.CUSTOMER)).thenReturn(5L);
        when(apps.countByStatusNot(ApplicationStatus.DRAFT)).thenReturn(9L);
        when(apps.countByStatus(ApplicationStatus.APPROVED)).thenReturn(2L);
        when(apps.countByStatus(ApplicationStatus.REJECTED)).thenReturn(1L);
        when(schemes.countByActiveTrue()).thenReturn(4L);
        when(officers.countByActiveTrue()).thenReturn(2L);
        when(institutions.countByActiveTrue()).thenReturn(1L);
        AdminDashboardResponse d = service.dashboard();
        assertEquals(5, d.getTotalApplicants());
        assertEquals(9, d.getTotalApplications());
        assertEquals(2, d.getApproved());
        assertEquals(1, d.getRejected());
        assertEquals(4, d.getActiveSchemes());
    }

    @Test
    void createOfficerHashesPasswordAssignsOfficerRoleAndAudits() {
        when(institutions.findById(3L)).thenReturn(Optional.of(inst));
        when(users.save(any(User.class))).thenAnswer(i -> { User u = i.getArgument(0); u.setId(10L); return u; });
        when(officers.save(any(LoanOfficer.class))).thenAnswer(i -> { LoanOfficer o = i.getArgument(0); o.setId(20L); return o; });
        OfficerDetailResponse r = service.createOfficer(req());
        ArgumentCaptor<User> cap = ArgumentCaptor.forClass(User.class);
        verify(users).save(cap.capture());
        User saved = cap.getValue();
        assertEquals(Role.OFFICER, saved.getRole());
        assertEquals("ravi@bank.test", saved.getEmail());
        assertNotEquals("Str0ngPass!", saved.getPassword());
        assertTrue(encoder.matches("Str0ngPass!", saved.getPassword()));
        assertEquals("EMP-77", r.getEmployeeId());
        ArgumentCaptor<String> details = ArgumentCaptor.forClass(String.class);
        verify(audit).log(eq("OFFICER_CREATED"), eq("OFFICER"), eq(20L), details.capture());
        assertFalse(details.getValue().contains("Str0ngPass!"));
        assertFalse(details.getValue().toLowerCase().contains("ravi@bank.test"));
    }

    @Test
    void createOfficerRejectsDuplicateEmployeeIdEmailAndPhone() {
        when(loanOfficerExists()).thenReturn(true);
        assertThrows(DuplicateResourceException.class, () -> service.createOfficer(req()));
        verify(users, never()).save(any());

        when(officers.existsByEmployeeIdIgnoreCase(any())).thenReturn(false);
        when(users.existsByEmailIgnoreCase("ravi@bank.test")).thenReturn(true);
        assertThrows(DuplicateResourceException.class, () -> service.createOfficer(req()));

        when(users.existsByEmailIgnoreCase(any())).thenReturn(false);
        when(users.existsByPhone("9876543210")).thenReturn(true);
        assertThrows(DuplicateResourceException.class, () -> service.createOfficer(req()));
    }

    private Boolean loanOfficerExists() { return officers.existsByEmployeeIdIgnoreCase("EMP-77"); }

    @Test
    void createOfficerRequiresExistingActiveInstitution() {
        when(institutions.findById(3L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.createOfficer(req()));
        inst.setActive(false);
        when(institutions.findById(3L)).thenReturn(Optional.of(inst));
        assertThrows(BadRequestException.class, () -> service.createOfficer(req()));
    }

    @Test
    void deactivatingOfficerWithOpenWorkloadIsRefused() {
        User u = User.builder().id(1L).fullName("O").build();
        LoanOfficer o = LoanOfficer.builder().id(5L).user(u).institution(inst).employeeId("E1").active(true).build();
        when(officers.findById(5L)).thenReturn(Optional.of(o));
        when(apps.countByAssignedOfficerAndStatusIn(eq(o), any(Collection.class))).thenReturn(2L);
        assertThrows(DuplicateResourceException.class, () -> service.setOfficerActive(5L, false));
        assertTrue(o.isActive());
        verify(audit, never()).log(any(), any(), any(), any());
    }

    @Test
    void deactivatingIdleOfficerWorksAndIsAudited() {
        User u = User.builder().id(1L).fullName("O").build();
        LoanOfficer o = LoanOfficer.builder().id(5L).user(u).institution(inst).employeeId("E1").active(true).build();
        when(officers.findById(5L)).thenReturn(Optional.of(o));
        service.setOfficerActive(5L, false);
        assertFalse(o.isActive());
        verify(audit).log(eq("OFFICER_DEACTIVATED"), eq("OFFICER"), eq(5L), any());
    }

    @Test
    void searchRejectsInvertedDateRange() {
        assertThrows(BadRequestException.class, () -> service.searchApplications(null, LocalDate.of(2026, 2, 1),
                LocalDate.of(2026, 1, 1), null, null, null, null, 0, 20));
    }

    @Test
    void timelineOfDraftOrMissingApplicationIs404() {
        when(apps.findById(1L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.timeline(1L));
        when(apps.findById(2L)).thenReturn(Optional.of(LoanApplicationEntity.builder().id(2L).status(ApplicationStatus.DRAFT).build()));
        assertThrows(ResourceNotFoundException.class, () -> service.timeline(2L));
    }

    @Test
    void institutionWithActiveOfficersCannotBeDeactivated() {
        when(institutions.findById(3L)).thenReturn(Optional.of(inst));
        when(officers.findByInstitution(inst)).thenReturn(List.of(LoanOfficer.builder().active(true).build()));
        assertThrows(DuplicateResourceException.class, () -> service.setInstitutionActive(3L, false));
        assertTrue(inst.isActive());
    }
}
