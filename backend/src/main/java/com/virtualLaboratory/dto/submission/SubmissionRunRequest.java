package com.virtualLaboratory.dto.submission;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SubmissionRunRequest(
    @NotBlank(message = "Code must not be blank")
    @Size(max = 65536, message = "Code must not exceed 65536 characters")
    String code,
    @NotNull(message = "Language ID is required")
    Long languageId,
    @Size(max = 16384, message = "Standard input must not exceed 16384 characters")
    String stdin
) {
}
