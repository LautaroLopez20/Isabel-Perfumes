package com.isabelperfumes.publicapi;

import com.isabelperfumes.settings.Configuracion;
import com.isabelperfumes.settings.ConfiguracionRepository;
import com.isabelperfumes.publicapi.dto.PublicConfigResponse;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Configuración del sitio público. Lee la fila id=1; si aún no existe
 * devuelve valores vacíos en lugar de fallar.
 */
@Service
@Transactional(readOnly = true)
public class PublicConfigService {

    private static final Long CONFIGURACION_ID = 1L;

    private final ConfiguracionRepository configuracionRepository;

    public PublicConfigService(ConfiguracionRepository configuracionRepository) {
        this.configuracionRepository = configuracionRepository;
    }

    public PublicConfigResponse get() {
        Configuracion configuracion = configuracionRepository.findById(CONFIGURACION_ID)
                .orElseGet(Configuracion::new);
        return new PublicConfigResponse(
                emptyIfNull(configuracion.getWhatsapp()),
                emptyIfNull(configuracion.getInstagram()),
                emptyIfNull(configuracion.getDireccion()),
                emptyIfNull(configuracion.getHorarios()),
                emptyIfNull(configuracion.getTextoRetiro()),
                emptyIfNull(configuracion.getHeroTitulo()),
                emptyIfNull(configuracion.getHeroSubtitulo()),
                emptyIfNull(configuracion.getSobreTexto()));
    }

    private String emptyIfNull(String value) {
        return value == null ? "" : value;
    }
}
