package com.isabelperfumes.common;

/**
 * Recurso inexistente. Se traduce a HTTP 404 en GlobalExceptionHandler.
 */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
