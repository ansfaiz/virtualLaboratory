package com.virtualLaboratory.execution;

/**
 * Provider-independent code execution result returned by a {@link CodeExecutionProvider}.
 */
public record ExecutionResult(
    String stdout,
    String stderr,
    Integer exitCode,
    boolean exitCodeKnown,
    Long executionMs,
    Long memoryKb,
    ExecutionStatus status,
    String diagnostics
) {
}
