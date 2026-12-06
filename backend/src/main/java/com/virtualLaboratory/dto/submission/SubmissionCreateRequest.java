package com.virtualLaboratory.dto.submission;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SubmissionCreateRequest(
    @NotNull Long assignmentId,
    @NotBlank @Size(max = 65536, message = "Code must not exceed 65536 characters") String code,
    @NotNull Long languageId
) {
}
