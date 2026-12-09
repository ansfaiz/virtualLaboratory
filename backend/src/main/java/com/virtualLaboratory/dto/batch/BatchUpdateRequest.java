package com.virtualLaboratory.dto.batch;

import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;

public record BatchUpdateRequest(
    @Pattern(regexp = ".*\\S.*", message = "Name must not be blank")
    String name,
    Integer year,
    LocalDate startDate
) {
    public BatchUpdateRequest(String name, Integer year) {
        this(name, year, null);
    }
}
