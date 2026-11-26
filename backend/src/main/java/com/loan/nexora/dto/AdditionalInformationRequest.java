package com.loan.nexora.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class AdditionalInformationRequest {
    @NotBlank(message = "Please describe what additional information/documents are required")
    private String comment;
}
