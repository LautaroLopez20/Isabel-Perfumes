package com.isabelperfumes.imagen.dto;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * Body de PUT /api/admin/perfumes/{id}/imagenes/orden.
 * La lista trae todos los ids del perfume en el nuevo orden;
 * {@code principalId} es opcional.
 */
public record ImagenOrdenRequest(
        @NotNull(message = "La lista de imágenes es obligatoria")
        @NotEmpty(message = "La lista de imágenes no puede estar vacía")
        List<Long> imagenIds,
        Long principalId) {
}
