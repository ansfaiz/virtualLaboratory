package com.virtualLaboratory.dto.section;

import jakarta.validation.constraints.Pattern;

public record SectionUpdateRequest(
    @Pattern(regexp = ".*\\S.*", message = "Name must not be blank")
    String name,
    Long teacherId
) {
}
