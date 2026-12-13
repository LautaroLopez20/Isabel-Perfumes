package com.isabelperfumes.imagen;

import org.springframework.web.multipart.MultipartFile;

/**
 * Puerta de salida al servicio de almacenamiento de imágenes (Cloudinary).
 * Se define como interfaz para poder testear {@link ImagenService} sin
 * credenciales reales.
 */
public interface ImageStorage {

    /** Sube una imagen y devuelve su URL pública y su public_id. */
    StoredImage upload(MultipartFile file);

    /** Elimina una imagen por su public_id. Debe ser idempotente. */
    void delete(String publicId);
}
