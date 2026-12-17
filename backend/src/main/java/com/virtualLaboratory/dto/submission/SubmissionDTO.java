package com.virtualLaboratory.dto.submission;

import java.time.Instant;

public record SubmissionDTO(
    Long id,
    Long collegeId,
    Long assignmentId,
    Long studentId,
    String studentName,
    String studentEmail,
    Integer assignmentMaxScore,
    String code,
    Instant submitAt,
    Integer marks,
    String feedback,
    String status,
    String stdout,
    String stderr,
    Integer exitCode,
    Long executionMs
) {
}
