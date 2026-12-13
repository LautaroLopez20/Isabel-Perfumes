package com.isabelperfumes.transfer.dto;

import java.math.BigDecimal;
import java.util.List;

import com.isabelperfumes.catalog.Concentracion;
import com.isabelperfumes.catalog.Genero;

/**
 * Fila canónica de exportación. Se serializa con naming snake_case
 * (presentacion_ml, precio_oferta, piramide_olfativa) para que el JSON
 * exportado coincida con las columnas del modelo y del CSV.
 * imagenes es solo referencia: en la importación no se cargan fotos.
 */
public record ExportRow(
        Long id,
        String nombre,
        String marca,
        boolean replica,
        String descripcion,
        String familia,
        Genero genero,
        Integer presentacionMl,
        Concentracion concentracion,
        BigDecimal precio,
        BigDecimal precioOferta,
        Integer stock,
        boolean destacado,
        boolean nuevo,
        String piramideOlfativa,
        List<String> imagenes
) {
}
