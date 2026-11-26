package com.loan.nexora.dto;

import lombok.*;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class OfficerDashboardResponse {
    private long assignedApplications;
    private long unassignedClaimable;
    private long underReview;
    private long additionalInformationRequired;
    private long approved;
    private long rejected;
    private long awaitingDisbursement;
    private long disbursed;
    private long pendingDocumentVerifications;
}
