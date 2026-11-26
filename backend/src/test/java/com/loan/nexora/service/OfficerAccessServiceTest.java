package com.loan.nexora.service;

import com.loan.nexora.entity.*;
import com.loan.nexora.exception.ForbiddenException;
import com.loan.nexora.repository.LoanApplicationRepository;
import com.loan.nexora.repository.LoanOfficerRepository;
import com.loan.nexora.security.AuthenticatedUserProvider;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OfficerAccessServiceTest {

    LoanApplicationRepository apps = mock(LoanApplicationRepository.class);
    LoanOfficerRepository officers = mock(LoanOfficerRepository.class);
    AuthenticatedUserProvider users = mock(AuthenticatedUserProvider.class);
    OfficerAccessService access = new OfficerAccessService(apps, officers, users);

    User userA = User.builder().id(1L).role(Role.OFFICER).build();
    User userB = User.builder().id(2L).role(Role.OFFICER).build();
    User admin = User.builder().id(3L).role(Role.ADMIN).build();
    User customer = User.builder().id(4L).role(Role.CUSTOMER).build();
    LoanOfficer officerA = LoanOfficer.builder().id(11L).user(userA).active(true).build();
    LoanOfficer officerB = LoanOfficer.builder().id(12L).user(userB).active(true).build();

    private LoanApplicationEntity app(LoanOfficer assigned) {
        LoanApplicationEntity a = LoanApplicationEntity.builder().id(5L).status(ApplicationStatus.UNDER_REVIEW).assignedOfficer(assigned).build();
        when(apps.findById(5L)).thenReturn(Optional.of(a));
        when(apps.findByIdForUpdate(5L)).thenReturn(Optional.of(a));
        return a;
    }

    private void loginAs(User u, LoanOfficer o) {
        when(users.getCurrentUser()).thenReturn(u);
        when(officers.findByUser(u)).thenReturn(Optional.ofNullable(o));
    }

    @Test
    void assignedOfficerHasAccess() {
        app(officerA); loginAs(userA, officerA);
        assertDoesNotThrow(() -> access.forAction(5L));
        assertDoesNotThrow(() -> access.forView(5L));
    }

    @Test
    void otherOfficerGets403ForViewAndAction() {
        app(officerA); loginAs(userB, officerB);
        assertThrows(ForbiddenException.class, () -> access.forView(5L));
        assertThrows(ForbiddenException.class, () -> access.forAction(5L));
    }

    @Test
    void unassignedApplicationCanBeViewedButNotActedOn() {
        app(null); loginAs(userB, officerB);
        assertDoesNotThrow(() -> access.forView(5L));
        assertThrows(ForbiddenException.class, () -> access.forAction(5L));
    }

    @Test
    void adminCanAccessEverything() {
        app(officerA); loginAs(admin, null);
        assertDoesNotThrow(() -> access.forAction(5L));
    }

    @Test
    void nonOfficerUserIsForbidden() {
        app(officerA); loginAs(customer, null);
        assertThrows(ForbiddenException.class, () -> access.forView(5L));
    }
}
