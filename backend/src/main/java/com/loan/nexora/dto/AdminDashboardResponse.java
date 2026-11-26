package com.loan.nexora.dto;

import lombok.*;
import java.util.List;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class AdminDashboardResponse {
    private long totalApplicants;
    private long totalApplications;
    private long awaitingReview;
    private long approved;
    private long rejected;
    private long pendingDocumentVerifications;
    private long activeSchemes;
    private long activeOfficers;
    private long activeInstitutions;
    private List<AdminActivityResponse> recentActivity;
}
