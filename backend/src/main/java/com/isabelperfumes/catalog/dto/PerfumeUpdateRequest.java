package com.isabelperfumes.catalog.dto;

import java.math.BigDecimal;

import com.isabelperfumes.catalog.Concentracion;
import com.isabelperfumes.catalog.Genero;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record PerfumeUpdateRequest(
        @NotBlank(message = "El nombre es obligatorio")
        String nombre,
        @NotBlank(message = "La marca es obligatoria")
        String marca,
        boolean replica,
        String descripcion,
        @NotNull(message = "La familia olfativa es obligatoria")
        Long familiaId,
        @NotNull(message = "El género es obligatorio")
        Genero genero,
        @NotNull(message = "La presentación es obligatoria")
        @Min(value = 1, message = "La presentación debe ser mayor a 0 ml")
        Integer presentacionMl,
        Concentracion concentracion,
        @NotNull(message = "El precio es obligatorio")
        @Digits(integer = 10, fraction = 2, message = "El precio debe tener como máximo 10 dígitos enteros y 2 decimales")
        BigDecimal precio,
        @DecimalMin(value = "0", message = "El precio de oferta no puede ser negativo")
        @Digits(integer = 10, fraction = 2, message = "El precio de oferta debe tener como máximo 10 dígitos enteros y 2 decimales")
        BigDecimal precioOferta,
        @NotNull(message = "El stock es obligatorio")
        @Min(value = 0, message = "El stock no puede ser negativo")
        Integer stock,
        boolean destacado,
        boolean nuevo,
        String piramideOlfativa
) {
    @AssertTrue(message = "El precio de oferta debe ser menor al precio")
    public boolean isPrecioOfertaValida() {
        return precioOferta == null || (precio != null && precioOferta.compareTo(precio) < 0);
    }
}
