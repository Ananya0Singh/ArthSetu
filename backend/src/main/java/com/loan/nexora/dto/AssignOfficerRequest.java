package com.loan.nexora.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AssignOfficerRequest {
    @NotNull(message = "officerId is required")
    private Long officerId;
}
