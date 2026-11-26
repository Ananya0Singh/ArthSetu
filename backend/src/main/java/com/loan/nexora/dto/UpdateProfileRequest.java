package com.loan.nexora.dto;

import com.loan.nexora.entity.EmploymentType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.time.LocalDate;

/**
 * Fields a customer may update on their own profile.
 * Deliberately excludes id, role and password (see SKILL requirement).
 */
@Data
public class UpdateProfileRequest {

    @NotBlank(message = "Full name is required")
    private String fullName;

    @NotBlank(message = "Email is required")
    @Email(message = "Email must be valid")
    private String email;

    @NotBlank(message = "Phone is required")
    @Pattern(regexp = "^[6-9][0-9]{9}$", message = "Phone must be a valid 10-digit number")
    private String phone;

    private LocalDate dateOfBirth;

    private String address;

    private EmploymentType employmentType;
}
