package com.virtualLaboratory.dto.assignment;

import java.time.Instant;
import java.util.List;

public record AssignmentDTO(
    Long id,
    Long collegeId,
    String title,
    String description,
    String starterCode,
    Long languageId,
    List<Long> sectionIds,
    Instant dueDate,
    Integer maxScore,
    String status,
    Long teacherId
) {
}
