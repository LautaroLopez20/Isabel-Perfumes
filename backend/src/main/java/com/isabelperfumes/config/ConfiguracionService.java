package com.isabelperfumes.config;

import com.isabelperfumes.config.dto.ConfiguracionResponse;
import com.isabelperfumes.config.dto.ConfiguracionUpdateRequest;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ConfiguracionService {

    private static final Long CONFIGURACION_ID = 1L;

    private final ConfiguracionRepository configuracionRepository;

    public ConfiguracionService(ConfiguracionRepository configuracionRepository) {
        this.configuracionRepository = configuracionRepository;
    }

    /**
     * Configuración para admin. Si la fila id=1 aún no existe (o algún campo
     * es null) devuelve cadenas vacías, igual que el endpoint público
     * ({@code PublicConfigService}): admin y público nunca divergen.
     * No crea la fila: eso solo ocurre en {@link #update}.
     */
    public ConfiguracionResponse get() {
        return toResponse(configuracionRepository.findById(CONFIGURACION_ID)
                .orElseGet(Configuracion::new));
    }

    public ConfiguracionResponse update(ConfiguracionUpdateRequest request) {
        Configuracion configuracion = configuracionRepository.findById(CONFIGURACION_ID)
                .orElseGet(this::createDefault);
        if (request.whatsapp() != null) {
            configuracion.setWhatsapp(request.whatsapp());
        }
        if (request.instagram() != null) {
            configuracion.setInstagram(request.instagram());
        }
        if (request.direccion() != null) {
            configuracion.setDireccion(request.direccion());
        }
        if (request.horarios() != null) {
            configuracion.setHorarios(request.horarios());
        }
        if (request.textoRetiro() != null) {
            configuracion.setTextoRetiro(request.textoRetiro());
        }
        if (request.heroTitulo() != null) {
            configuracion.setHeroTitulo(request.heroTitulo());
        }
        if (request.heroSubtitulo() != null) {
            configuracion.setHeroSubtitulo(request.heroSubtitulo());
        }
        if (request.sobreTexto() != null) {
            configuracion.setSobreTexto(request.sobreTexto());
        }
        return toResponse(configuracionRepository.save(configuracion));
    }

    private Configuracion createDefault() {
        Configuracion configuracion = new Configuracion();
        configuracion.setId(CONFIGURACION_ID);
        return configuracionRepository.save(configuracion);
    }

    private ConfiguracionResponse toResponse(Configuracion configuracion) {
        return new ConfiguracionResponse(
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
