package com.virtualLaboratory.dto.submission;

public record SubmissionRunResponse(
    String stdout,
    String stderr,
    Integer exitCode,
    Long executionMs
) {
}
