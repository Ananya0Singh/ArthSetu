package com.loan.nexora.dto;

import com.loan.nexora.entity.OfficerDocumentDecision;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class OfficerDocumentDecisionRequest {
    @NotNull(message = "A decision is required")
    private OfficerDocumentDecision decision;
    @Size(max = 1000, message = "Remarks are too long")
    private String remarks;
}
