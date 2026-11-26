package com.loan.nexora.dto;

import lombok.*;

import java.util.Map;

/** Officer view: the customer view plus extracted data/text. Labelled AI PRE-VERIFICATION, never "bank verified". */
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class OfficerDocumentVerificationResponse {
    private DocumentVerificationResponse verification;
    private String contentType;
    private String extractionMethod;
    private Double aiConfidence;
    /** Sensitive identifiers are masked. */
    private Map<String, String> extractedData;
    private String extractedText;
    private String disclaimer;
}
