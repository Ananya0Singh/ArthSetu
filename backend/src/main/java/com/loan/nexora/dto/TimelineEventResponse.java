package com.loan.nexora.dto;

import com.loan.nexora.entity.ApplicationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** Customer-facing view of one ApplicationHistory row (no separate timeline store exists). */
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class TimelineEventResponse {
    private String eventType;
    private String label;
    private String description;
    private ApplicationStatus status;
    private LocalDateTime at;
}
