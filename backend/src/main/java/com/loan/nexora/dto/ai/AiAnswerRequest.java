package com.loan.nexora.dto.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AiAnswerRequest {
    /** The question being answered (as returned by next-question). If omitted, the message is treated as a free-form requirement. */
    private String questionKey;
    @NotBlank(message = "Please type your answer")
    @Size(max = 1000, message = "Answer is too long")
    private String message;
}
