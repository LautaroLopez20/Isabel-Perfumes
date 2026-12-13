package com.isabelperfumes.config;

import java.util.HashMap;
import java.util.Map;

import com.cloudinary.Cloudinary;
import com.isabelperfumes.imagen.CloudinaryImageStorage;
import com.isabelperfumes.imagen.ImageStorageException;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CloudinaryConfigTest {

    private final CloudinaryConfig config = new CloudinaryConfig();

    @Test
    void blankUrlStillStartsWithoutCredentials() {
        assertNotNull(config.cloudinary(""));
        assertNotNull(config.cloudinary(null));
    }

    @Test
    void malformedUrlDoesNotFailStartup() {
        // Antes de la corrección el contexto no arrancaba con una URL mala.
        assertNotNull(config.cloudinary("cloudinary://solo-clave"));
        assertNotNull(config.cloudinary("esto no es una url"));
        assertNotNull(config.cloudinary("https://ejemplo.com"));
    }

    @Test
    void validUrlLoadsCredentials() {
        Map<String, Object> parsed = new HashMap<>();

        String error = CloudinaryConfig.applyCredentials(parsed,
                "cloudinary://mi-key:mi-secret@mi-nube");

        assertNull(error);
        assertEquals("mi-nube", parsed.get("cloud_name"));
        assertEquals("mi-key", parsed.get("api_key"));
        assertEquals("mi-secret", parsed.get("api_secret"));
    }

    @Test
    void malformedUrlReturnsClearErrorInsteadOfThrowing() {
        assertEquals(CloudinaryConfig.INVALID_URL_MESSAGE,
                CloudinaryConfig.applyCredentials(new HashMap<>(), "cloudinary://solo-clave"));
        assertEquals(CloudinaryConfig.INVALID_URL_MESSAGE,
                CloudinaryConfig.applyCredentials(new HashMap<>(), "esto no es una url"));
        assertNull(CloudinaryConfig.applyCredentials(new HashMap<>(), ""));
        assertNull(CloudinaryConfig.applyCredentials(new HashMap<>(), null));
    }

    @Test
    void uploadFailsClearlyWhenUrlIsMalformed() {
        CloudinaryImageStorage storage = new CloudinaryImageStorage(
                new Cloudinary(new HashMap<>()), "cloudinary://solo-clave");
        MockMultipartFile file = new MockMultipartFile("files", "a.jpg", "image/jpeg", "x".getBytes());

        ImageStorageException e = assertThrows(ImageStorageException.class,
                () -> storage.upload(file));

        assertTrue(e.getMessage().contains("CLOUDINARY_URL"));
    }

    @Test
    void uploadFailsClearlyWhenUrlIsMissing() {
        CloudinaryImageStorage storage = new CloudinaryImageStorage(
                new Cloudinary(new HashMap<>()), "");
        MockMultipartFile file = new MockMultipartFile("files", "a.jpg", "image/jpeg", "x".getBytes());

        ImageStorageException e = assertThrows(ImageStorageException.class,
                () -> storage.upload(file));

        assertTrue(e.getMessage().contains("CLOUDINARY_URL"));
    }
}
