package com.isabelperfumes.catalog.dto;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public record ImagenOrdenRequest(
        @NotNull(message = "La lista de imágenes es obligatoria")
        @NotEmpty(message = "La lista de imágenes no puede estar vacía")
        List<Long> imagenIds,
        Long principalId) {
}