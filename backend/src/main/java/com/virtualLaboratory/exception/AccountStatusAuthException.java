package com.virtualLaboratory.exception;

import lombok.Getter;

@Getter
public class AccountStatusAuthException extends RuntimeException {
    private final String errorCode;
    private final String rejectionReason;

    public AccountStatusAuthException(String errorCode, String message, String rejectionReason) {
        super(message);
        this.errorCode = errorCode;
        this.rejectionReason = rejectionReason;
    }
}
