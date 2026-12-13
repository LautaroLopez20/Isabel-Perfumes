package com.isabelperfumes.config;

import java.util.Optional;

import com.isabelperfumes.config.dto.ConfiguracionResponse;
import com.isabelperfumes.config.dto.ConfiguracionUpdateRequest;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ConfiguracionServiceTest {

    private final ConfiguracionRepository configuracionRepository = mock(ConfiguracionRepository.class);

    private final ConfiguracionService service = new ConfiguracionService(configuracionRepository);

    private Configuracion existingConfig() {
        Configuracion configuracion = new Configuracion();
        configuracion.setId(1L);
        configuracion.setWhatsapp("5491100000000");
        configuracion.setInstagram("@isabelperfumes");
        return configuracion;
    }

    @Test
    void getReturnsStoredValues() {
        when(configuracionRepository.findById(1L)).thenReturn(Optional.of(existingConfig()));

        ConfiguracionResponse response = service.get();

        assertEquals("5491100000000", response.whatsapp());
        assertEquals("@isabelperfumes", response.instagram());
    }

    @Test
    void getWithoutRowReturnsEmptyValues() {
        when(configuracionRepository.findById(1L)).thenReturn(Optional.empty());

        ConfiguracionResponse response = service.get();

        // Consistente con el endpoint público: cadenas vacías, no null.
        assertEquals("", response.whatsapp());
        assertEquals("", response.heroTitulo());
        assertEquals("", response.sobreTexto());
    }

    @Test
    void getMergesNullFieldsToEmpty() {
        Configuracion parcial = new Configuracion();
        parcial.setId(1L);
        parcial.setWhatsapp("5491100000000");
        when(configuracionRepository.findById(1L)).thenReturn(Optional.of(parcial));

        ConfiguracionResponse response = service.get();

        assertEquals("5491100000000", response.whatsapp());
        assertEquals("", response.instagram());
        assertEquals("", response.direccion());
        assertEquals("", response.horarios());
        assertEquals("", response.textoRetiro());
        assertEquals("", response.heroTitulo());
        assertEquals("", response.heroSubtitulo());
        assertEquals("", response.sobreTexto());
    }

    @Test
    void updateKeepsFieldsSentAsNull() {
        Configuracion configuracion = existingConfig();
        when(configuracionRepository.findById(1L)).thenReturn(Optional.of(configuracion));
        when(configuracionRepository.save(any(Configuracion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ConfiguracionResponse response = service.update(new ConfiguracionUpdateRequest(
                null, "@nueva", null, null, null, null, null, null));

        assertEquals("5491100000000", response.whatsapp());
        assertEquals("@nueva", response.instagram());
    }

    @Test
    void updateCreatesRowWhenMissing() {
        when(configuracionRepository.findById(1L)).thenReturn(Optional.empty());
        when(configuracionRepository.save(any(Configuracion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ConfiguracionResponse response = service.update(new ConfiguracionUpdateRequest(
                "5491100000000", null, null, null, null, null, null, null));

        assertEquals("5491100000000", response.whatsapp());
    }

    @Test
    void updateOnMissingRowSavesOnce() {
        when(configuracionRepository.findById(1L)).thenReturn(Optional.empty());
        when(configuracionRepository.save(any(Configuracion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.update(new ConfiguracionUpdateRequest(
                "5491145678901", null, null, null, null, null, null, null));

        // Crear la fila por defecto y persistir el cambio debe ser una sola escritura.
        verify(configuracionRepository, times(1)).save(any(Configuracion.class));
    }
}
