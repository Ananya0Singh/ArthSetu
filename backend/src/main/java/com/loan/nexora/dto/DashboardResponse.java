package com.loan.nexora.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class DashboardResponse {
    private int activeLoans;
    private BigDecimal totalApprovedAmount;
    private BigDecimal totalOutstanding;
    private BigDecimal totalRepaid;
    private NextEmi nextEmi;
    private long unreadNotifications;
    private List<NotificationResponse> recentNotifications;
    private List<LoanAccountResponse> loans;

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class NextEmi {
        private Long loanAccountId;
        private BigDecimal amount;
        private LocalDate dueDate;
    }
}
