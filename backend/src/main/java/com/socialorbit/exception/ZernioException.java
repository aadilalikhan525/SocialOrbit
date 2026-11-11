package com.socialorbit.exception;

import org.springframework.http.HttpStatus;

public class ZernioException extends RuntimeException {

    private final HttpStatus status;
    private final String errorType;

    public ZernioException(HttpStatus status, String errorType, String message) {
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
