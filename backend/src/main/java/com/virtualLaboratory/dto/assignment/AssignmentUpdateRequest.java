package com.virtualLaboratory.dto.assignment;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.time.Instant;
import java.util.List;

public record AssignmentUpdateRequest(
    @Pattern(regexp = ".*\\S.*", message = "Title must not be blank")
    String title,
    @Pattern(regexp = ".*\\S.*", message = "Description must not be blank")
    String description,
    String starterCode,
    Instant dueDate,
    @Positive Integer maxScore,
    Long languageId,
    List<Long> sectionIds
) {
    public AssignmentUpdateRequest(String title,
                                   String description,
                                   String starterCode,
                                   Instant dueDate,
                                   Integer maxScore) {
        this(title, description, starterCode, dueDate, maxScore, null, null);
    }
}
