package com.virtualLaboratory.dto.user;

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
    List<Long> coordinatorDepartmentIds
) {
}
