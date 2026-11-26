package com.loan.nexora.dto;

import lombok.*;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class LoanOfficerResponse {
    private Long id;
    private String fullName;
    private String employeeId;
    private String designation;
    private InstitutionResponse institution;
}
