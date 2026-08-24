package com.payos.exception;

public class IdempotencyConflictException extends PayOsException {
    public IdempotencyConflictException(String message) {
        super(message);
    }
}
