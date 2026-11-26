package com.loan.nexora.dto;

import lombok.*;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class OfficerDetailResponse {
    private Long id;
    private String fullName;
    private String email;
    private String employeeId;
    private String designation;
    private boolean active;
    private InstitutionResponse institution;
    /** Applications currently assigned and still open (UNDER_REVIEW / ADDITIONAL_INFORMATION_REQUIRED / SUBMITTED). */
    private long openWorkload;
    private long totalAssigned;
}
