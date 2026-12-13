package com.isabelperfumes.catalog.dto;

/**
 * Etiquetas del perfume. Un valor null deja la etiqueta sin cambios (PATCH).
 */
public record EtiquetaUpdateRequest(Boolean destacado, Boolean nuevo) {
}
