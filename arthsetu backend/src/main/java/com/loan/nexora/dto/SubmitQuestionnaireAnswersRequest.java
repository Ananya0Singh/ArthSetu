package com.loan.nexora.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.Map;

/**
 * questionKey -> raw answer value (as text, whatever the question's
 * type — see QuestionnaireAnswer for the per-type string format).
 * Partial submissions are allowed: answer only what you have so far,
 * come back later for the rest. See QuestionnaireStateResponse.complete
 * for whether everything currently required has been answered.
 */
@Data
public class SubmitQuestionnaireAnswersRequest {

    @NotEmpty(message = "At least one answer must be provided")
    private Map<String, String> answers;
}
