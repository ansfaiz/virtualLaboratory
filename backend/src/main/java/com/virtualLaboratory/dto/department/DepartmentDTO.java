package com.virtualLaboratory.dto.department;

import java.time.Instant;

public record DepartmentDTO(
    Long id,
    Long collegeId,
    String name,
    String code,
    boolean active,
    long studentCount,
    long teacherCount,
    Instant createdAt,
    Instant updatedAt
) {
}
