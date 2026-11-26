package com.loan.nexora.dto;

import com.loan.nexora.entity.ApplicationStatus;
import lombok.*;
import java.time.LocalDateTime;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class ApplicationHistoryResponse {
    private Long id;
    private String eventType;
    private ApplicationStatus previousStatus;
    private ApplicationStatus newStatus;
    private String description;
    private String performedByName;
    private LocalDateTime createdAt;
}
