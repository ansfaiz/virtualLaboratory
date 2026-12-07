package com.virtualLaboratory.execution;

import org.springframework.http.HttpStatus;

/**
 * Thrown when no execution provider is configured or the active provider is unavailable.
 */
public class ExecutionUnavailableException extends ExecutionException {

    public ExecutionUnavailableException(String message) {
        super(HttpStatus.SERVICE_UNAVAILABLE, message);
    }

    public ExecutionUnavailableException(String message, Throwable cause) {
        super(HttpStatus.SERVICE_UNAVAILABLE, message, cause);
    }
}
