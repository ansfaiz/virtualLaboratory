package com.virtualLaboratory.dto.department;

import jakarta.validation.constraints.NotNull;

public record DepartmentStatusUpdateRequest(
    @NotNull(message = "Active status is required")
    Boolean active
) {
}
