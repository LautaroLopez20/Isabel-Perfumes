package com.isabelperfumes.media;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * Test unitario del {@link ImageDeletionListener} que verifica que
 * las excepciones de Cloudinary sean capturadas y registradas,
 * pero nunca propagadas al código cliente, y que la eliminación
 * remota se ejecute con el publicId del evento.
 */
class ImageDeletionListenerTest {

    private final ImageStorage imageStorage = mock(ImageStorage.class);
    private final ImageDeletionListener listener = new ImageDeletionListener(imageStorage);

    private static final String PUBLIC_ID = "isabel-perfumes/aqua-edt-100";

    @Test
    void handleImageDeletionEventDeletesImageInStorage() {
        listener.handleImageDeletionEvent(new ImageDeletionEvent(PUBLIC_ID));

        verify(imageStorage).delete(PUBLIC_ID);
    }

    @Test
    void handleImageDeletionEventSwallowsStorageException() {
        doThrow(new RuntimeException("Cloudinary caído"))
                .when(imageStorage).delete(PUBLIC_ID);

        assertDoesNotThrow(() -> listener.handleImageDeletionEvent(
                new ImageDeletionEvent(PUBLIC_ID)),
                "La excepción de Cloudinary no debe propagarse después del commit");
    }

    @Test
    void handleImageDeletionEventWithBlankPublicIdSkipsStorage() {
        listener.handleImageDeletionEvent(new ImageDeletionEvent("   "));

        verify(imageStorage, never()).delete(anyString());
    }

    @Test
    void handleImageDeletionEventWithNullPublicIdSkipsStorage() {
        listener.handleImageDeletionEvent(new ImageDeletionEvent(null));

        verify(imageStorage, never()).delete(anyString());
    }

    @Test
    void listenerIsRegisteredAsSpringBean() {
        new ApplicationContextRunner()
                .withUserConfiguration(ImageDeletionListener.class)
                .withBean(ImageStorage.class, () -> imageStorage)
                .run(context -> assertThat(context)
                        .hasSingleBean(ImageDeletionListener.class));
    }
}
