package com.isabelperfumes.media;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.event.TransactionPhase;

/**
 * Escucha {@link ImageDeletionEvent} y elimina la imagen en Cloudinary
 * DESPUÉS del commit de la transacción.
 * Si falla la llamada a Cloudinary, se captura y registra, pero nunca se
 * propaga al fallo de la transacción original.
 */
@Component
public class ImageDeletionListener {

    private static final Logger log = LoggerFactory.getLogger(ImageDeletionListener.class);

    private final ImageStorage imageStorage;

    public ImageDeletionListener(ImageStorage imageStorage) {
        this.imageStorage = imageStorage;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleImageDeletionEvent(ImageDeletionEvent event) {
        String publicId = event.publicId();
        if (publicId == null || publicId.isBlank()) {
            return;
        }
        try {
            imageStorage.delete(publicId);
        } catch (Exception e) {
            // El commit ya ocurrió; nunca relanzar la excepción para no afectar
            // la consistencia vista por el cliente.
            log.warn(
                    "No se pudo eliminar la imagen de Cloudinary (publicId={}) después del commit",
                    publicId, e);
        }
    }
}