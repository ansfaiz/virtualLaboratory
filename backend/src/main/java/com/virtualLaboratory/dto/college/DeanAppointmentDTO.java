package com.virtualLaboratory.dto.college;

import java.time.Instant;

public record DeanAppointmentDTO(
    Long id,
    Long collegeId,
    Long userId,
    String deanName,
    String deanEmail,
    String designation,
    boolean active,
    Long appointedByUserId,
    Instant appointedAt,
    Long revokedByUserId,
    Instant revokedAt
) {
}
