package com.isabelperfumes.settings;

import java.util.Optional;

import com.isabelperfumes.settings.dto.ConfiguracionResponse;
import com.isabelperfumes.settings.dto.ConfiguracionUpdateRequest;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ConfiguracionServiceTest {

    private final ConfiguracionRepository configuracionRepository = mock(ConfiguracionRepository.class);

    private final ConfiguracionService service = new ConfiguracionService(configuracionRepository);

    @BeforeEach
    void setUp() {
        // save devuelve la misma entidad (como hace el repositorio real)
        when(configuracionRepository.save(any(Configuracion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private Configuracion existingConfig() {
        Configuracion configuracion = new Configuracion();
        configuracion.setId(1L);
        configuracion.setWhatsapp("5491100000000");
        configuracion.setInstagram("@isabelperfumes");
        configuracion.setDireccion("Av. Corrientes 1234, CABA");
        configuracion.setHorarios("Lun a vie 10 a 20 hs");
        configuracion.setTextoRetiro("Retiro en local sin turno");
        configuracion.setHeroTitulo("Perfumes que cuentan historias");
        configuracion.setHeroSubtitulo("Réplicas inspiradas en los clásicos");
        configuracion.setSobreTexto("Somos una perfumería familiar en Buenos Aires.");
        return configuracion;
    }

    private ConfiguracionUpdateRequest noRequest() {
        return new ConfiguracionUpdateRequest(null, null, null, null, null, null, null, null);
    }

    // --- get ---

    @Test
    void getWithExistingRowReturnsMappedValues() {
        when(configuracionRepository.findById(1L)).thenReturn(Optional.of(existingConfig()));

        ConfiguracionResponse response = service.get();

        assertEquals("5491100000000", response.whatsapp());
        assertEquals("@isabelperfumes", response.instagram());
        assertEquals("Av. Corrientes 1234, CABA", response.direccion());
        assertEquals("Lun a vie 10 a 20 hs", response.horarios());
        assertEquals("Retiro en local sin turno", response.textoRetiro());
        assertEquals("Perfumes que cuentan historias", response.heroTitulo());
        assertEquals("Réplicas inspiradas en los clásicos", response.heroSubtitulo());
        assertEquals("Somos una perfumería familiar en Buenos Aires.", response.sobreTexto());
        verify(configuracionRepository, never()).save(any(Configuracion.class));
    }

    @Test
    void getWithoutRowReturnsEmptyStringsAndDoesNotCreateRow() {
        when(configuracionRepository.findById(1L)).thenReturn(Optional.empty());

        ConfiguracionResponse response = service.get();

        assertNotNull(response.whatsapp());
        assertNotNull(response.instagram());
        assertNotNull(response.direccion());
        assertNotNull(response.horarios());
        assertNotNull(response.textoRetiro());
        assertNotNull(response.heroTitulo());
        assertNotNull(response.heroSubtitulo());
        assertNotNull(response.sobreTexto());
        assertEquals("", response.whatsapp());
        assertEquals("", response.instagram());
        assertEquals("", response.direccion());
        assertEquals("", response.horarios());
        assertEquals("", response.textoRetiro());
        assertEquals("", response.heroTitulo());
        assertEquals("", response.heroSubtitulo());
        assertEquals("", response.sobreTexto());
        verify(configuracionRepository, never()).save(any(Configuracion.class));
    }

    @Test
    void getWithPartialRowReturnsEmptyStringForMissingFields() {
        Configuracion parcial = new Configuracion();
        parcial.setId(1L);
        parcial.setWhatsapp("5491122233344");
        parcial.setHeroTitulo("Nueva temporada");
        when(configuracionRepository.findById(1L)).thenReturn(Optional.of(parcial));

        ConfiguracionResponse response = service.get();

        assertEquals("5491122233344", response.whatsapp());
        assertEquals("Nueva temporada", response.heroTitulo());
        assertEquals("", response.instagram());
        assertEquals("", response.direccion());
        assertEquals("", response.horarios());
        assertEquals("", response.textoRetiro());
        assertEquals("", response.heroSubtitulo());
        assertEquals("", response.sobreTexto());
        verify(configuracionRepository, never()).save(any(Configuracion.class));
    }

    // --- update ---

    @Test
    void updateOnExistingRowOnlyChangesNonNullFieldsAndSavesOnce() {
        Configuracion existing = existingConfig();
        when(configuracionRepository.findById(1L)).thenReturn(Optional.of(existing));

        ConfiguracionUpdateRequest request = new ConfiguracionUpdateRequest(
                "5491199998888", null, null, null, null, null, null, null);
        ConfiguracionResponse response = service.update(request);

        verify(configuracionRepository, times(1)).save(any(Configuracion.class));
        assertEquals("5491199998888", response.whatsapp());
        assertEquals("@isabelperfumes", response.instagram());
        assertEquals("Av. Corrientes 1234, CABA", response.direccion());
        assertEquals("Lun a vie 10 a 20 hs", response.horarios());
        assertEquals("Retiro en local sin turno", response.textoRetiro());
        assertEquals("Perfumes que cuentan historias", response.heroTitulo());
        assertEquals("Réplicas inspiradas en los clásicos", response.heroSubtitulo());
        assertEquals("Somos una perfumería familiar en Buenos Aires.", response.sobreTexto());
    }

    @Test
    void updateWithoutRowCreatesConfigWithIdOneAndSavesExactlyOnce() {
        when(configuracionRepository.findById(1L)).thenReturn(Optional.empty());

        ConfiguracionResponse response = service.update(noRequest());

        ArgumentCaptor<Configuracion> captor = ArgumentCaptor.forClass(Configuracion.class);
        verify(configuracionRepository, times(1)).save(captor.capture());
        Configuracion saved = captor.getValue();
        assertEquals(1L, saved.getId());
        assertEquals("", response.whatsapp());
        assertEquals("", response.instagram());
    }

    @Test
    void updateWithAllFieldsPersistsEveryField() {
        when(configuracionRepository.findById(1L)).thenReturn(Optional.empty());

        ConfiguracionUpdateRequest request = new ConfiguracionUpdateRequest(
                "5491177776666",
                "@isabel.perfumes",
                "Av. Santa Fe 4567, CABA",
                "Sáb 10 a 14 hs",
                "Envíos a todo el país por encomienda",
                "Otoño 2026",
                "Las mejores réplicas al mejor precio",
                "Atención personalizada por WhatsApp");
        ConfiguracionResponse response = service.update(request);

        ArgumentCaptor<Configuracion> captor = ArgumentCaptor.forClass(Configuracion.class);
        verify(configuracionRepository, times(1)).save(captor.capture());
        Configuracion saved = captor.getValue();
        assertEquals(1L, saved.getId());
        assertEquals("5491177776666", saved.getWhatsapp());
        assertEquals("@isabel.perfumes", saved.getInstagram());
        assertEquals("Av. Santa Fe 4567, CABA", saved.getDireccion());
        assertEquals("Sáb 10 a 14 hs", saved.getHorarios());
        assertEquals("Envíos a todo el país por encomienda", saved.getTextoRetiro());
        assertEquals("Otoño 2026", saved.getHeroTitulo());
        assertEquals("Las mejores réplicas al mejor precio", saved.getHeroSubtitulo());
        assertEquals("Atención personalizada por WhatsApp", saved.getSobreTexto());

        assertEquals("5491177776666", response.whatsapp());
        assertEquals("@isabel.perfumes", response.instagram());
        assertEquals("Av. Santa Fe 4567, CABA", response.direccion());
        assertEquals("Sáb 10 a 14 hs", response.horarios());
        assertEquals("Envíos a todo el país por encomienda", response.textoRetiro());
        assertEquals("Otoño 2026", response.heroTitulo());
        assertEquals("Las mejores réplicas al mejor precio", response.heroSubtitulo());
        assertEquals("Atención personalizada por WhatsApp", response.sobreTexto());
    }
}
