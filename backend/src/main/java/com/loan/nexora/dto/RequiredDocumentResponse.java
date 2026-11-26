package com.loan.nexora.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RequiredDocumentResponse {
    private Long id;
    private String documentName;
    private boolean mandatory;
    private boolean uploaded;
    /** Why a conditional document is required, e.g. "scStatus = true"; null for always-required documents. */
    private String requiredBecause;
    private com.loan.nexora.entity.DocumentVerificationStatus aiVerificationStatus;
}
