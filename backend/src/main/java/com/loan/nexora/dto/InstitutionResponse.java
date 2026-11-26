package com.loan.nexora.dto;

import com.loan.nexora.entity.InstitutionType;
import lombok.*;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class InstitutionResponse {
    private Long id;
    private String name;
    private InstitutionType institutionType;
    private String city;
    private String state;
    private boolean active;
}
