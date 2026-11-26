package com.loan.nexora.dto;

import lombok.*;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class OfficerProfileResponse {
    private Long officerId;
    private String fullName;
    private String email;
    private String employeeId;
    private String designation;
    private boolean active;
    private InstitutionResponse institution;
}
