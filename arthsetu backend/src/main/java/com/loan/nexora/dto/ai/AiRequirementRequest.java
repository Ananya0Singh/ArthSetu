package com.loan.nexora.dto.ai;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class AiRequirementRequest {
    @NotBlank(message = "Please describe your loan requirement")
    private String message;
}
