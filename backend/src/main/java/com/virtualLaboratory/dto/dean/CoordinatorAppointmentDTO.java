package com.virtualLaboratory.dto.dean;

import java.time.Instant;

public record CoordinatorAppointmentDTO(
    Long id,
    Long collegeId,
    Long batchId,
    String batchName,
    Integer batchYear,
    Long teacherUserId,
    String teacherName,
    String teacherEmail,
    String employeeId,
    String departmentName,
    boolean active,
    String appointedByName,
    Instant appointedAt,
    String revokedByName,
    Instant revokedAt,
    String revokeReason
) {
}
