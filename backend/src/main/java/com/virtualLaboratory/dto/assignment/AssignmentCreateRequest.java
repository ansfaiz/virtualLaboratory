package com.virtualLaboratory.dto.assignment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Instant;
import java.util.List;

public record AssignmentCreateRequest(
    @NotBlank String title,
    @NotBlank String description,
    String starterCode,
    @NotNull Long languageId,
    @NotEmpty List<Long> sectionIds,
    @NotNull Instant dueDate,
    @Positive Integer maxScore
) {
}
