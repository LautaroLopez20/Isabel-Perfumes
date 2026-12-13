package com.isabelperfumes.common;

/**
 * Conflicto de negocio (familia en uso, nombre duplicado).
 * Se traduce a HTTP 409 en GlobalExceptionHandler.
 */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
