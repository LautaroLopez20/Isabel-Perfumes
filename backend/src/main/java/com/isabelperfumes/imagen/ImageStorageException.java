package com.isabelperfumes.imagen;

/**
 * Falló el servicio de imágenes externo (Cloudinary). Se traduce a HTTP 502
 * en GlobalExceptionHandler.
 */
public class ImageStorageException extends RuntimeException {

    public ImageStorageException(String message) {
        super(message);
    }

    public ImageStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
