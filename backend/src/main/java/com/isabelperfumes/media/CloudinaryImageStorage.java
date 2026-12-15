package com.isabelperfumes.media;

import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import com.cloudinary.Cloudinary;
import com.isabelperfumes.common.ImageStorageException;
import com.isabelperfumes.media.CloudinaryConfig;

/**
 * Implementación de {@link ImageStorage} sobre Cloudinary.
 * Carpeta de subida: {@code isabel-perfumes}.
 *
 * <p>Sin {@code CLOUDINARY_URL} (o con una URL mal formada) no se hacen
 * llamadas de red: se lanza {@link ImageStorageException} con un mensaje
 * claro (HTTP 502).</p>
 */
@Component
public class CloudinaryImageStorage implements ImageStorage {

    static final String FOLDER = "isabel-perfumes";

    private static final String NOT_CONFIGURED_MESSAGE = "El servicio de imágenes no está configurado (falta la variable CLOUDINARY_URL)";

    private final Cloudinary cloudinary;
    /** null si el servicio es utilizable; si no, el mensaje de error claro. */
    private final String configError;

    public CloudinaryImageStorage(Cloudinary cloudinary,
                                  @Value("${CLOUDINARY_URL:}") String cloudinaryUrl) {
        this.cloudinary = cloudinary;
        if (cloudinaryUrl == null || cloudinaryUrl.isBlank()) {
            this.configError = NOT_CONFIGURED_MESSAGE;
        } else {
            // Misma validación que el bean: si la URL está mal formada, el
            // error claro aparece acá, al usar el servicio, y no al arrancar.
            this.configError = CloudinaryConfig.applyCredentials(new HashMap<>(), cloudinaryUrl);
        }
    }

    @Override
    public StoredImage upload(MultipartFile file) {
        requireConfigured();
        try {
            Map<String, Object> options = new HashMap<>();
            options.put("folder", FOLDER);
            @SuppressWarnings("unchecked")
            Map<String, Object> result = cloudinary.uploader().upload(file.getBytes(), options);
            String url = (String) result.get("secure_url");
            if (url == null) {
                url = (String) result.get("url");
            }
            String publicId = (String) result.get("public_id");
            if (url == null || publicId == null) {
                throw new ImageStorageException(
                        "El servicio de imágenes devolvió una respuesta inválida");
            }
            return new StoredImage(url, publicId);
        } catch (ImageStorageException e) {
            throw e;
        } catch (Exception e) {
            throw new ImageStorageException("No se pudo subir la imagen al servicio de imágenes", e);
        }
    }

    @Override
    public void delete(String publicId) {
        if (publicId == null || publicId.isBlank()) {
            return;
        }
        requireConfigured();
        try {
            Map<String, Object> options = new HashMap<>();
            @SuppressWarnings("unchecked")
            Map<String, Object> result = cloudinary.uploader().destroy(publicId, options);
            String status = result == null ? null : String.valueOf(result.get("result"));
            // "ok" y "not found" se consideran éxito (borrado idempotente).
            if (status != null && !status.equals("ok") && !status.equals("not found")) {
                throw new ImageStorageException(
                        "No se pudo eliminar la imagen del servicio de imágenes");
            }
        } catch (ImageStorageException e) {
            throw e;
        } catch (Exception e) {
            throw new ImageStorageException("No se pudo eliminar la imagen del servicio de imágenes", e);
        }
    }

    private void requireConfigured() {
        if (configError != null) {
            throw new ImageStorageException(configError);
        }
    }
}