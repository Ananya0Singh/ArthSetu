package com.loan.nexora.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class RejectionRequest {
    @NotBlank(message = "A reason is required to reject an application")
    private String reason;
}
