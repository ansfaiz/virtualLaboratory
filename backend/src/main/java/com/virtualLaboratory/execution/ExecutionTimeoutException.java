package com.virtualLaboratory.execution;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an execution provider times out before completing execution.
 */
public class ExecutionTimeoutException extends ExecutionException {

    public ExecutionTimeoutException(String message) {
        super(HttpStatus.GATEWAY_TIMEOUT, message);
    }

    public ExecutionTimeoutException(String message, Throwable cause) {
        super(HttpStatus.GATEWAY_TIMEOUT, message, cause);
    }
}
