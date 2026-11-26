package com.loan.nexora.dto;

import com.loan.nexora.entity.ApplicationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoanApplicationResponse {
    private Long id;
    private String applicationNumber;
    /** Null until the applicant selects a scheme (see /recommendation/select). */
    private Long schemeId;
    private String schemeName;
    /** Null until the "purposeCategory" questionnaire answer is submitted. */
    private String category;
    private BigDecimal amountRequested;
    private BigDecimal approvedAmount;
    private String purpose;
    private ApplicationStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime submittedAt;
}
