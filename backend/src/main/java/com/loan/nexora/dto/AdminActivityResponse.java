package com.loan.nexora.dto;

import com.loan.nexora.entity.ApplicationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class AdminActivityResponse {
    private Long applicationId;
    private String applicationNumber;
    private String eventType;
    private ApplicationStatus newStatus;
    private String description;
    private String performedByName;
    private LocalDateTime at;
}
