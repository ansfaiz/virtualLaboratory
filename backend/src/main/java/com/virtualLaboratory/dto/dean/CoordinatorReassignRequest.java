package com.virtualLaboratory.dto.dean;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CoordinatorReassignRequest(
    @NotNull(message = "Teacher user ID is required")
    Long teacherUserId,

    @Size(max = 300, message = "Reason must not exceed 300 characters")
    String reason
) {
}
