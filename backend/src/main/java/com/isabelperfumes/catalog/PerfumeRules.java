package com.isabelperfumes.catalog;

import java.math.BigDecimal;

import com.isabelperfumes.common.BadRequestException;

/**
 * Reglas de negocio numéricas del perfume, compartidas entre el CRUD
 * (PerfumeService) y la importación (ImportRowNormalizer) para que ambas
 * validaciones no se dispersen.
 */
public final class PerfumeRules {

    private PerfumeRules() {
    }

    /** Valida precio, oferta, stock y presentación con los mensajes del CRUD. */
    public static void validate(BigDecimal precio, BigDecimal precioOferta, Integer stock,
            Integer presentacionMl) {
        if (presentacionMl == null || presentacionMl <= 0) {
            throw new BadRequestException("La presentación debe ser mayor a 0 ml");
        }
        if (precio == null || precio.signum() < 0) {
            throw new BadRequestException("El precio no puede ser negativo");
        }
        if (stock == null || stock < 0) {
            throw new BadRequestException("El stock no puede ser negativo");
        }
        if (precioOferta != null && precioOferta.compareTo(precio) >= 0) {
            throw new BadRequestException("El precio de oferta debe ser menor al precio");
        }
    }
}
