package com.virtualLaboratory.dto.college;

import java.time.Instant;

public record CollegeRegistrationResponse(
    Long requestId,
    String collegeName,
    String collegeCode,
    String status,
    Instant expiresAt,
    Instant submittedAt
) {
}
