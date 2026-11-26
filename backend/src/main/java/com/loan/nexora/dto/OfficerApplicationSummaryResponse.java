package com.loan.nexora.dto;

import com.loan.nexora.entity.ApplicationStatus;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class OfficerApplicationSummaryResponse {
    private Long id;
    private String applicationNumber;
    private String applicantName;
    private BigDecimal amountRequested;
    private String schemeName;
    private ApplicationStatus status;
    private String assignedOfficerName;
    private LocalDateTime createdAt;
}
