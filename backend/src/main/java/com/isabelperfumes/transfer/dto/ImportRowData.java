package com.isabelperfumes.transfer.dto;

import java.math.BigDecimal;

/**
 * Datos clave de una fila de importación, ya normalizados.
 * Los campos inválidos llegan en null (el motivo está en el mensaje de la fila).
 */
public record ImportRowData(
        String nombre,
        String marca,
        Integer presentacionMl,
        BigDecimal precio,
        Integer stock,
        String familia
) {
}
