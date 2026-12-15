package com.isabelperfumes.catalog;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.isabelperfumes.common.BadRequestException;

/**
 * Reglas de negocio numéricas del perfume, compartidas entre el CRUD
 * (PerfumeService) y la importación (ImportRowNormalizer) para que ambas
 * validaciones no se dispersen.
 * <p>
 * Fuente única de reglas: {@link #collectErrors} acumula todos los mensajes;
 * {@link #validate} lanza {@link BadRequestException} con ellos unidos por "; ".
 */
public final class PerfumeRules {

    private PerfumeRules() {
    }

    /**
     * Acumula TODOS los mensajes de error (no corta en el primero). Cada regla
     * aporta su mensaje si se cumple la condición inválida.
     */
    public static List<String> collectErrors(BigDecimal precio, BigDecimal precioOferta,
            Integer presentacionMl, Integer stock) {
        List<String> errores = new ArrayList<>();

        // Presentación
        if (presentacionMl == null) {
            errores.add("La presentación es obligatoria");
        } else if (presentacionMl <= 0) {
            errores.add("La presentación debe ser mayor a 0 ml");
        }

        // Precio
        if (precio == null) {
            errores.add("El precio es obligatorio");
        } else if (precio.signum() < 0) {
            errores.add("El precio no puede ser negativo");
        }

        // Stock
        if (stock == null) {
            errores.add("El stock es obligatorio");
        } else if (stock < 0) {
            errores.add("El stock no puede ser negativo");
        }

        // Oferta >= 0
        if (precioOferta != null && precioOferta.signum() < 0) {
            errores.add("El precio de oferta no puede ser negativo");
        }

        // Oferta < precio
        if (precioOferta != null && precio != null && precioOferta.compareTo(precio) >= 0) {
            errores.add("El precio de oferta debe ser menor al precio");
        }

        return errores;
    }

    /**
     * Usa {@link #collectErrors} y, si hay errores, lanza
     * {@link BadRequestException} con los mensajes unidos por "; ".
     */
    public static void validate(BigDecimal precio, BigDecimal precioOferta, Integer stock,
            Integer presentacionMl) {
        List<String> errores = collectErrors(precio, precioOferta, presentacionMl, stock);
        if (!errores.isEmpty()) {
            throw new BadRequestException(String.join("; ", errores));
        }
    }
}
