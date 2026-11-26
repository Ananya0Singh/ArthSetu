package com.loan.nexora.dto;

import lombok.Data;

@Data
public class ApprovalRequest {
    /** Optional; defaults to the requested amount when omitted. Must be > 0 and <= the requested amount. */
    private java.math.BigDecimal approvedAmount;
    private String comment;
}
