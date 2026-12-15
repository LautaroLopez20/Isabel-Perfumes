package com.isabelperfumes.settings.dto;

public record ConfiguracionResponse(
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