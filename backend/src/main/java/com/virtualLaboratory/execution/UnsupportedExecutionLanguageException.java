package com.virtualLaboratory.execution;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an active VLS language has no supported mapping for the active provider.
 */
public class UnsupportedExecutionLanguageException extends ExecutionException {

    public UnsupportedExecutionLanguageException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
