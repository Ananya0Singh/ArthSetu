package com.loan.nexora.dto.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AiRequirementRequest {
    @NotBlank(message = "Please describe your loan requirement")
    @Size(max = 1000, message = "Requirement is too long")
    private String message;
}
