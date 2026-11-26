package com.loan.nexora.service;

import com.loan.nexora.dto.LoginRequest;
import com.loan.nexora.dto.RegisterRequest;
import com.loan.nexora.entity.EmploymentType;
import com.loan.nexora.entity.Role;
import com.loan.nexora.entity.User;
import com.loan.nexora.exception.DuplicateResourceException;
import com.loan.nexora.exception.InvalidCredentialsException;
import com.loan.nexora.repository.UserRepository;
import com.loan.nexora.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AuthServiceTest {

    UserRepository users = mock(UserRepository.class);
    BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    AuthService auth = new AuthService(users, encoder, mock(JwtUtil.class));

    private RegisterRequest request(String email) {
        RegisterRequest r = new RegisterRequest();
        r.setFullName("Test User"); r.setEmail(email); r.setPhone("9876543210"); r.setPassword("Passw0rd@1");
        r.setDateOfBirth(LocalDate.of(1990, 1, 1)); r.setAddress("Delhi"); r.setEmploymentType(EmploymentType.values()[0]);
        return r;
    }

    @Test
    void duplicateEmailIsCaseInsensitive() {
        when(users.existsByEmailIgnoreCase("a@x.com")).thenReturn(true);
        assertThrows(DuplicateResourceException.class, () -> auth.register(request("  A@X.com ")));
    }

    @Test
    void registrationAlwaysCreatesHashedCustomerWithNormalisedEmail() {
        when(users.save(any(User.class))).thenAnswer(i -> { User u = i.getArgument(0); u.setId(1L); return u; });
        auth.register(request("New@X.COM"));
        ArgumentCaptor<User> c = ArgumentCaptor.forClass(User.class);
        verify(users).save(c.capture());
        assertEquals(Role.CUSTOMER, c.getValue().getRole());
        assertEquals("new@x.com", c.getValue().getEmail());
        assertNotEquals("Passw0rd@1", c.getValue().getPassword());
        assertTrue(encoder.matches("Passw0rd@1", c.getValue().getPassword()));
    }

    @Test
    void registrationRequestCannotCarryARole() {
        assertTrue(Arrays.stream(RegisterRequest.class.getDeclaredFields()).noneMatch(f -> f.getName().equalsIgnoreCase("role")));
    }

    @Test
    void invalidLoginGivesGenericError() {
        when(users.findByEmailIgnoreCase(any())).thenReturn(Optional.empty());
        LoginRequest l = new LoginRequest(); l.setEmail("nobody@x.com"); l.setPassword("whatever");
        assertThrows(InvalidCredentialsException.class, () -> auth.login(l));
    }
}
