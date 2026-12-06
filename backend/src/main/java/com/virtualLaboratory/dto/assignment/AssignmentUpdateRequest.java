package com.virtualLaboratory.dto.assignment;

import jakarta.validation.constraints.Positive;
import java.time.LocalDateTime;
import java.util.List;

public record AssignmentUpdateRequest(
    String title,
    String description,
    String starterCode,
    LocalDateTime dueDate,
    @Positive Integer maxScore,
    Long languageId,
    List<Long> sectionIds
) {
    public AssignmentUpdateRequest(String title,
                                   String description,
                                   String starterCode,
                                   LocalDateTime dueDate,
                                   Integer maxScore) {
        this(title, description, starterCode, dueDate, maxScore, null, null);
    }
}
