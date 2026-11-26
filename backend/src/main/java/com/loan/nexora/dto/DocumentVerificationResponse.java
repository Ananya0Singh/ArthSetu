package com.loan.nexora.dto;

import com.loan.nexora.entity.DocumentVerificationStatus;
import com.loan.nexora.entity.OfficerDocumentDecision;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Customer-facing AI pre-verification view. No extracted text/data, prompts or file paths. */
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class DocumentVerificationResponse {
    private Long documentId;
    private String originalFileName;
    /** Always "AI PRE-VERIFICATION" — this is NOT bank/KYC verification. */
    @Builder.Default
    private String verificationType = "AI PRE-VERIFICATION";
    private String expectedDocumentType;
    private String detectedDocumentType;
    private DocumentVerificationStatus verificationStatus;
    private Boolean readable;
    private Boolean correctDocumentType;
    private Boolean requiredFieldsPresent;
    private List<String> missingFields;
    private List<String> issues;
    private List<String> warnings;
    private LocalDate expiryDate;
    private Boolean expired;
    private boolean reuploadRequired;
    private String aiSummary;
    private OfficerDocumentDecision officerDecision;
    private String officerRemarks;
    private LocalDateTime verifiedAt;
}
