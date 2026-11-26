package com.loan.nexora.dto;

import jakarta.validation.constraints.*;
import lombok.*;

import java.time.LocalDate;

/** ADMIN-only. The initial password is supplied by the admin, hashed with BCrypt, and never logged or returned. */
@Data @NoArgsConstructor @AllArgsConstructor
public class CreateOfficerRequest {
    @NotBlank @Size(max = 120) private String fullName;
    @NotBlank @Email @Size(max = 160) private String email;
    @NotBlank @Pattern(regexp = "^[6-9][0-9]{9}$", message = "Phone must be a valid 10-digit number") private String phone;
    @NotBlank @Size(min = 8, max = 100) private String password;
    @NotBlank @Size(max = 40) private String employeeId;
    @Size(max = 80) private String designation;
    @NotNull private Long institutionId;
    @NotNull @Past private LocalDate dateOfBirth;
}
