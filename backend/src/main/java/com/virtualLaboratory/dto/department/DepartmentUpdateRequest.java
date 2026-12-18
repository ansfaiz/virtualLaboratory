package com.virtualLaboratory.dto.department;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DepartmentUpdateRequest(
    @NotBlank(message = "Department name is required")
    @Size(max = 120, message = "Department name must not exceed 120 characters")
    String name,

    @NotBlank(message = "Department code is required")
    @Size(max = 32, message = "Department code must not exceed 32 characters")
    String code
) {
}
