package com.virtualLaboratory.execution;

/**
 * Normalized outcome classification returned by a {@link CodeExecutionProvider}.
 */
public enum ExecutionStatus {
    COMPLETED,
    COMPILATION_ERROR,
    RUNTIME_ERROR,
    TIMEOUT,
    PROVIDER_ERROR
}
