package com.virtualLaboratory.dto.analytics;

public record GlobalAdminAnalyticsDTO(
    long totalColleges,
    long activeColleges,
    long suspendedColleges,
    long pendingCollegeRequests,
    long totalGlobalAdmins,
    long totalDeans,
    long totalTeachers,
    long totalStudents,
    long totalLanguages
) {
}
