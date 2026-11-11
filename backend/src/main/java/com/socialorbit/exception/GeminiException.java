package com.socialorbit.exception;

import org.springframework.http.HttpStatus;

public class GeminiException extends RuntimeException {

    private final HttpStatus status;
    private final String errorType;

    public GeminiException(HttpStatus status, String errorType, String message) {
        super(message);
        this.status = status;
        this.errorType = errorType;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getErrorType() {
        return errorType;
    }
}
