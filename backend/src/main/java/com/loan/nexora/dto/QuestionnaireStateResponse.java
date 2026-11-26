package com.loan.nexora.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuestionnaireStateResponse {
    /** True once every currently-applicable required question has an answer. */
    private boolean complete;
    private List<QuestionDefinitionResponse> questions;
}
