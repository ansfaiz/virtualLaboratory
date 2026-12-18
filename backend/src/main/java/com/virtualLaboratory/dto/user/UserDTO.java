package com.virtualLaboratory.dto.user;

import java.time.Instant;
import java.util.List;

public record UserDTO(
    Long id,
    String name,
    String email,
    String role,
    String accountStatus,
    boolean active,
    Long collegeId,
    String collegeName,
    Long batchId,
    List<Long> coordinatorBatchIds,
    Long departmentId,
    String departmentName,
    String rollNumber,
    String employeeId,
    String designation,
    String rejectionReason,
    Instant reviewedAt
) {
}
