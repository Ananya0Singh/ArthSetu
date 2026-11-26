package com.loan.nexora.dto;

import com.loan.nexora.entity.DocumentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentResponse {
    private Long id;
    private String originalFileName;
    private String contentType;
    private long fileSize;
    private String documentTypeName;
    private DocumentStatus status;
    private LocalDateTime uploadedAt;
    /** AI pre-verification status (null if not yet processed). Not an official verification. */
    private com.loan.nexora.entity.DocumentVerificationStatus aiVerificationStatus;
    private com.loan.nexora.entity.OfficerDocumentDecision officerDecision;
    /** Officer's reason when a document was rejected / a re-upload was requested (shown to the customer). */
    private String officerRemarks;
    /** True for the latest upload of its required-document slot; older uploads stay as history only. */
    private boolean current;
}
