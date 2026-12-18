package com.virtualLaboratory.dto.department;

public record PublicDepartmentDTO(
    Long id,
    Long collegeId,
    String name,
    String code
) {
}
