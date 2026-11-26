package com.loan.nexora.dto;

import com.loan.nexora.entity.ApplicationStatus;
import lombok.*;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class ApplicationStatusResponse {
    private ApplicationStatus status;
    private String message;
}
