package com.loan.nexora.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class SelectRecommendationRequest {

    @NotNull(message = "Scheme is required")
    private Long schemeId;
}
