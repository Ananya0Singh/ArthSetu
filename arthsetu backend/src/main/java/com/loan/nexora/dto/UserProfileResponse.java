package com.loan.nexora.dto;

import com.loan.nexora.entity.EmploymentType;
import com.loan.nexora.entity.Role;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserProfileResponse {
    private Long id;
    private String fullName;
    private String email;
    private String phone;
    private LocalDate dateOfBirth;
    private String address;
    private EmploymentType employmentType;
    private Role role;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
