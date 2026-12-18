package com.virtualLaboratory.dto.user;

public record RegistrationResponse(
    Long userId,
    String email,
    String accountType,
    String accountStatus,
    Long collegeId,
    Long departmentId
) {
}
