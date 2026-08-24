package com.payos.exception;

public class PayOsException extends RuntimeException {
    public PayOsException(String message) {
        super(message);
    }

    public PayOsException(String message, Throwable cause) {
        super(message, cause);
    }
}
