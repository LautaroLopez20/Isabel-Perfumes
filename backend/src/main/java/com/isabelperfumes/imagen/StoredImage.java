package com.isabelperfumes.imagen;

/**
 * Resultado de subir una imagen al servicio de almacenamiento externo.
 */
public record StoredImage(String url, String publicId) {
}
