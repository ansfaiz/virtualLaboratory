package com.virtualLaboratory.execution;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an active execution provider returns an invalid response or fails upstream.
 */
public class ExecutionProviderException extends ExecutionException {

    public ExecutionProviderException(String message) {
        super(HttpStatus.BAD_GATEWAY, message);
    }

    public ExecutionProviderException(String message, Throwable cause) {
        super(HttpStatus.BAD_GATEWAY, message, cause);
    }
}
