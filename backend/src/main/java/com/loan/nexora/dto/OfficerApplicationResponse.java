package com.loan.nexora.dto;

import com.loan.nexora.entity.ApplicationStatus;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class OfficerApplicationResponse {
    private Long id;
    private String applicationNumber;

    private String applicantName;
    private String applicantEmail;
    private String applicantPhone;

    private BigDecimal amountRequested;
    private BigDecimal approvedAmount;
    private String purpose;
    private String category;
    private ApplicationStatus status;

    private Long schemeId;
    private String schemeName;

    private Map<String, String> questionnaireAnswers;
    private List<DocumentResponse> documents;
    private CalculatorResponse latestCalculation;

    private String assignedOfficerName;
    private LocalDateTime assignedAt;

    private List<ApplicationHistoryResponse> history;
}
