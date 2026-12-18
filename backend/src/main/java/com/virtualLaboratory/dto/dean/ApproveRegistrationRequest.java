package com.virtualLaboratory.dto.dean;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ApproveRegistrationRequest(
    Long existingBatchId,
    @Valid CreateBatchPayload createBatch
) {
    public record CreateBatchPayload(
        @NotBlank(message = "Batch name is required")
        @Size(max = 100, message = "Batch name must not exceed 100 characters")
        String name,

        @NotNull(message = "Batch year is required")
        Integer year,

        @NotNull(message = "Batch start date is required")
        LocalDate startDate
    ) {
    }
}
