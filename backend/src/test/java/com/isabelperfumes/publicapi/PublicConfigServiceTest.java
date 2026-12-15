package com.isabelperfumes.publicapi;

import java.util.Optional;

import com.isabelperfumes.settings.Configuracion;
import com.isabelperfumes.settings.ConfiguracionRepository;
import com.isabelperfumes.publicapi.dto.PublicConfigResponse;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PublicConfigServiceTest {

    private final ConfiguracionRepository configuracionRepository =
            mock(ConfiguracionRepository.class);

    private final PublicConfigService service = new PublicConfigService(configuracionRepository);

    @Test
    void getWithoutRowReturnsEmptyValuesInsteadOfFailing() {
        when(configuracionRepository.findById(1L)).thenReturn(Optional.empty());

        PublicConfigResponse response = service.get();

        assertEquals("", response.whatsapp());
        assertEquals("", response.instagram());
        assertEquals("", response.direccion());
        assertEquals("", response.horarios());
        assertEquals("", response.textoRetiro());
        assertEquals("", response.heroTitulo());
        assertEquals("", response.heroSubtitulo());
        assertEquals("", response.sobreTexto());
    }

    @Test
    void getWithRowReturnsStoredValues() {
        Configuracion configuracion = new Configuracion(1L, "5491100000000", "@isabelperfumes",
                "Av. Principal 123", "Lun a Sáb de 10 a 19", "Retiro en tienda",
                "Perfumes que se sienten", "Réplicas al mejor precio", "Sobre Isabel Perfumes");
        when(configuracionRepository.findById(1L)).thenReturn(Optional.of(configuracion));

        PublicConfigResponse response = service.get();

        assertEquals("5491100000000", response.whatsapp());
        assertEquals("@isabelperfumes", response.instagram());
        assertEquals("Av. Principal 123", response.direccion());
        assertEquals("Lun a Sáb de 10 a 19", response.horarios());
        assertEquals("Retiro en tienda", response.textoRetiro());
        assertEquals("Perfumes que se sienten", response.heroTitulo());
        assertEquals("Réplicas al mejor precio", response.heroSubtitulo());
        assertEquals("Sobre Isabel Perfumes", response.sobreTexto());
    }

    @Test
    void getWithPartialRowKeepsEmptyStringsForMissingFields() {
        Configuracion configuracion = new Configuracion();
        configuracion.setId(1L);
        configuracion.setWhatsapp("5491100000000");
        when(configuracionRepository.findById(1L)).thenReturn(Optional.of(configuracion));

        PublicConfigResponse response = service.get();

        assertEquals("5491100000000", response.whatsapp());
        assertEquals("", response.heroTitulo());
    }
}
