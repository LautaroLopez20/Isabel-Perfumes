package com.isabelperfumes.publicapi.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.isabelperfumes.catalog.Concentracion;
import com.isabelperfumes.catalog.Genero;

/**
 * Perfume tal como lo ve el visitante. Nunca expone el stock numérico:
 * solo el booleano {@code disponible} (stock > 0), que es lo que usa el
 * público para decidir si hay botón de contacto.
 */
public record PublicPerfumeResponse(
        Long id,
        String nombre,
        String marca,
        boolean replica,
        String descripcion,
        FamiliaRef familia,
        Genero genero,
        Integer presentacionMl,
        Concentracion concentracion,
        BigDecimal precio,
        BigDecimal precioOferta,
        boolean disponible,
        boolean destacado,
        boolean nuevo,
        String piramideOlfativa,
        List<ImagenRef> imagenes,
        LocalDateTime createdAt
) {
    /** Familia olfativa resumida (id + nombre). */
    public record FamiliaRef(Long id, String nombre) {
    }

    /** Imagen de la galería, ya ordenada por su posición. */
    public record ImagenRef(String url, boolean principal) {
    }
}
