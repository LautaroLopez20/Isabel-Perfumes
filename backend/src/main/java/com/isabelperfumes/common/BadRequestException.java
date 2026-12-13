package com.isabelperfumes.common;

/**
 * Datos inválidos detectados en la lógica de negocio.
 * Se traduce a HTTP 400 en GlobalExceptionHandler.
 */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
