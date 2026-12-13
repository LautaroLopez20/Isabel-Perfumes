package com.isabelperfumes.transfer;

/**
 * Error de conversión de un campo puntual de una fila.
 * El normalizador la captura y acumula el mensaje en la fila.
 */
class InvalidFieldValueException extends RuntimeException {

    InvalidFieldValueException(String message) {
        super(message);
    }
}
