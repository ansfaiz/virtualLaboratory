package com.virtualLaboratory.dto.submission;

import com.virtualLaboratory.execution.ExecutionStatus;

public record SubmissionRunResponse(
    String stdout,
    String stderr,
    Integer exitCode,
    Long executionMs,
    ExecutionStatus status,
    Long memoryKb,
    String diagnostics
) {
}
