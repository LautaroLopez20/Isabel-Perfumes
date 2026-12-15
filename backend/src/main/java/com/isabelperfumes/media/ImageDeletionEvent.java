package com.isabelperfumes.media;

/**
 * Evento de dominio publicado cuando se va a eliminar una imagen de Cloudinary
 * después del commit de la transacción.
 * Los listeners se suscriben a este tipo con {@link org.springframework.transaction.event.TransactionalEventListener}.
 */
public record ImageDeletionEvent(String publicId) {
}