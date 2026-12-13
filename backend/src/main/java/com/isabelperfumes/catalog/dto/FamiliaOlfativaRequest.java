package com.isabelperfumes.catalog.dto;

import jakarta.validation.constraints.NotBlank;

public record FamiliaOlfativaRequest(
        @NotBlank(message = "El nombre de la familia olfativa es obligatorio")
        String nombre
) {
}
