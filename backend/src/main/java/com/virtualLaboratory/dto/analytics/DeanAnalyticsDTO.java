package com.virtualLaboratory.dto.analytics;

public record DeanAnalyticsDTO(
    Long collegeId,
    String collegeName,
    long totalUsers,
    long totalTeachers,
    long totalStudents,
    long totalBatches,
    long totalSections,
    long totalSubmissions,
    long pendingRegistrations,
    long totalDepartments,
    long activeCoordinators
) {
}
