/**
 * Campos opcionales: un valor null deja el valor actual sin cambios (PUT tipo merge).
 */
package com.isabelperfumes.settings.dto;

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