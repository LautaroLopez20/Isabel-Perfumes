package com.isabelperfumes.common;

import java.util.List;

/**
 * Respuesta paginada común de la API. page es 0-based.
 */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
}
