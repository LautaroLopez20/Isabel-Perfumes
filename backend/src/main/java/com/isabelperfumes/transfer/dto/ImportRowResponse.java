package com.isabelperfumes.transfer.dto;

/**
 * Fila devuelta por la vista previa de importación.
 * fila: en CSV es la fila física del archivo (la cabecera es la 1);
 * en JSON es la posición del objeto dentro del array (desde 1).
 */
public record ImportRowResponse(
        int fila,
        ImportRowStatus estado,
        String mensaje,
        ImportRowData datos
) {
}
