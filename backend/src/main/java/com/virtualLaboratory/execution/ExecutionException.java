package com.virtualLaboratory.execution;

import org.springframework.http.HttpStatus;

/**
 * Base exception for provider-independent code execution failures.
 */
public class ExecutionException extends RuntimeException {

    private final HttpStatus status;

    public ExecutionException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public ExecutionException(HttpStatus status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
