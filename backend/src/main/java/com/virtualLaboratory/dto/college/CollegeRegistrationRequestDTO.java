package com.virtualLaboratory.dto.college;

import java.time.Instant;

public record CollegeRegistrationRequestDTO(
    Long id,
    String collegeName,
    String collegeCode,
    String officialEmail,
    String websiteUrl,
    String address,
    String applicantName,
    String applicantEmail,
    String applicantDesignation,
    String applicantPhone,
    String status,
    String rejectionReason,
    Long reviewedByUserId,
    Instant reviewedAt,
    Long approvedCollegeId,
    Instant expiresAt,
    Instant createdAt
) {
}
