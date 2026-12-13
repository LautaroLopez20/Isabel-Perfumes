package com.isabelperfumes.transfer;

import java.math.BigDecimal;
import java.util.List;

import com.isabelperfumes.catalog.Concentracion;
import com.isabelperfumes.catalog.FamiliaOlfativa;
import com.isabelperfumes.catalog.Genero;
import com.isabelperfumes.transfer.dto.ImportRowData;

/**
 * Fila de importación ya convertida a tipos y validada contra las mismas
 * reglas que el CRUD. Los campos inválidos llegan en null y el motivo está
 * en {@link #errores()}.
 */
public record NormalizedImportRow(
        int fila,
        Long id,
        String nombre,
        String marca,
        String descripcion,
        String piramideOlfativa,
        FamiliaOlfativa familia,
        String familiaSolicitada,
        Genero genero,
        Concentracion concentracion,
        Integer presentacionMl,
        BigDecimal precio,
        BigDecimal precioOferta,
        Integer stock,
        boolean replica,
        boolean destacado,
        boolean nuevo,
        List<String> errores
) {

    public boolean valida() {
        return errores.isEmpty();
    }

    /** Datos clave normalizados que devuelve la vista previa. */
    public ImportRowData datos() {
        String familiaNombre = familia != null ? familia.getNombre() : null;
        if (familiaNombre == null && familiaSolicitada != null && !familiaSolicitada.isBlank()) {
            familiaNombre = familiaSolicitada;
        }
        return new ImportRowData(nombre, marca, presentacionMl, precio, stock, familiaNombre);
    }
}
