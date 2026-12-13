package com.isabelperfumes.config;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.HashMap;
import java.util.Map;

import com.cloudinary.Cloudinary;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Bean de Cloudinary leído de la variable de entorno {@code CLOUDINARY_URL}
 * (formato {@code cloudinary://api_key:api_secret@cloud_name}).
 *
 * <p>El arranque nunca falla por esta variable: si no está definida o está
 * mal formada, se crea un Cloudinary con valores vacíos y las operaciones de
 * subida/borrado fallan después con {@link com.isabelperfumes.imagen.ImageStorageException}
 * (HTTP 502) y un mensaje claro (ver {@link #applyCredentials}).</p>
 *
 * <p>La URL se parsea a mano y se construye el SDK con el mapa de
 * configuración (evita depender de constructores menos estables del SDK).</p>
 */
@Configuration
public class CloudinaryConfig {

    private static final Logger log = LoggerFactory.getLogger(CloudinaryConfig.class);

    static final String INVALID_URL_MESSAGE =
            "CLOUDINARY_URL inválida: no se pudo interpretar. "
                    + "Formato esperado cloudinary://api_key:api_secret@cloud_name";

    /**
     * Valida {@code CLOUDINARY_URL} y, si es válida, carga las credenciales en
     * {@code config}. Devuelve {@code null} cuando no hay error (variable
     * ausente o válida) o el mensaje de error claro si está mal formada.
     * Nunca lanza: quien llame decide cómo reaccionar (el bean arranca igual
     * y el servicio de imágenes reporta el error al usarse).
     */
    public static String applyCredentials(Map<String, Object> config, String cloudinaryUrl) {
        if (cloudinaryUrl == null || cloudinaryUrl.isBlank()) {
            config.putIfAbsent("cloud_name", "");
            config.putIfAbsent("api_key", "");
            config.putIfAbsent("api_secret", "");
            return null;
        }
        URI uri;
        try {
            uri = new URI(cloudinaryUrl.trim());
        } catch (URISyntaxException e) {
            return INVALID_URL_MESSAGE;
        }
        String userInfo = uri.getUserInfo();
        String cloudName = uri.getHost();
        if (userInfo == null || !userInfo.contains(":") || cloudName == null || cloudName.isBlank()) {
            return INVALID_URL_MESSAGE;
        }
        int separator = userInfo.indexOf(':');
        config.put("cloud_name", cloudName);
        config.put("api_key", userInfo.substring(0, separator));
        config.put("api_secret", userInfo.substring(separator + 1));
        return null;
    }

    @Bean
    public Cloudinary cloudinary(@Value("${CLOUDINARY_URL:}") String cloudinaryUrl) {
        Map<String, Object> config = new HashMap<>();
        config.put("secure", true);

        String error = applyCredentials(config, cloudinaryUrl);
        if (error != null) {
            // No se detiene el arranque: se avisa y las operaciones de
            // imágenes fallarán con este mensaje al usarse.
            log.warn("{} Se inició sin credenciales de Cloudinary; "
                    + "las operaciones de imágenes fallarán al usarse.", error);
        }
        return new Cloudinary(config);
    }
}
