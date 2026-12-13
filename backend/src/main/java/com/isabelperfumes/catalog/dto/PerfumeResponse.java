package com.isabelperfumes.catalog.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.isabelperfumes.catalog.Concentracion;
import com.isabelperfumes.catalog.Genero;

public record PerfumeResponse(
        Long id,
        String nombre,
        String marca,
        boolean replica,
        String descripcion,
        Long familiaId,
        String familiaNombre,
        Genero genero,
        Integer presentacionMl,
        Concentracion concentracion,
        BigDecimal precio,
        BigDecimal precioOferta,
        Integer stock,
        boolean destacado,
        boolean nuevo,
        String piramideOlfativa,
        boolean conFoto,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
