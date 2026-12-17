package com.virtualLaboratory.dto.college;

import java.time.Instant;

public record CollegeDTO(
    Long id,
    String name,
    String code,
    String officialEmail,
    String websiteUrl,
    String address,
    String status,
    Long approvedByUserId,
    Instant approvedAt,
    Instant suspendedAt,
    String suspensionReason,
    DeanAppointmentDTO activeDean,
    Instant createdAt,
    Instant updatedAt
) {
}
