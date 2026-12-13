package com.isabelperfumes.transfer.dto;

/** Error de fila reportado al confirmar la importación. */
public record ImportError(int fila, String mensaje) {
}
