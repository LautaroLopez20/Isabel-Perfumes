package com.isabelperfumes.imagen.dto;

/**
 * Representación de una imagen para la API admin.
 */
public record ImagenResponse(Long id, String url, Integer orden, boolean principal) {
}
