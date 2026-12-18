package com.virtualLaboratory.dto.dean;

import jakarta.validation.constraints.NotNull;

public record CoordinatorAppointRequest(
    @NotNull(message = "Batch ID is required")
    Long batchId,

    @NotNull(message = "Teacher user ID is required")
    Long teacherUserId
) {
}
