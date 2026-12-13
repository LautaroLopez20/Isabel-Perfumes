package com.isabelperfumes.config.dto;

/**
 * Campos opcionales: un valor null deja el valor actual sin cambios (PUT tipo merge).
 */
public record ConfiguracionUpdateRequest(
        String whatsapp,
        String instagram,
        String direccion,
        String horarios,
        String textoRetiro,
        String heroTitulo,
        String heroSubtitulo,
        String sobreTexto
) {
}
