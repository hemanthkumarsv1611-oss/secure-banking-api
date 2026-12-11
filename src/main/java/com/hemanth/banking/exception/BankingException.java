package com.hemanth.banking.exception;

import org.springframework.http.HttpStatus;

/**
 * Base class for every business-rule failure. Each subclass decides which HTTP status the
 * client receives, and GlobalExceptionHandler turns it into a clean JSON error.
 */
public abstract class BankingException extends RuntimeException {

    private final HttpStatus status;

    protected BankingException(String message, HttpStatus status) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
