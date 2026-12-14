package com.isabelperfumes.catalog;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import com.isabelperfumes.auth.AdminSessionIntegrationSupport;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * La migración V3 crea un índice único case-insensitive sobre la clave natural
 * (lower(nombre), lower(marca), presentacion_ml). Se comprueba contra
 * PostgreSQL real que la base rechaza el duplicado y que la API lo reporta
 * como 409 en lugar de romper con un 500.
 */
class FlywayV3IntegrationTest extends AdminSessionIntegrationSupport {

    private static final String NOMBRE = "Sauvage QA";
    private static final String MARCA = "Dior QA";
    private static final int ML = 100;
    private static final String DUPLICATE_INDEX = "idx_perfume_natural_key_lower";

    @Autowired
    private PerfumeRepository perfumeRepository;

    @Autowired
    private FamiliaOlfativaRepository familiaOlfativaRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void removeLeftoverNaturalKey() {
        deleteNaturalKey();
    }

    @AfterEach
    void cleanupNaturalKey() {
        deleteNaturalKey();
    }

    @Test
    void uniqueIndexRejectsCaseInsensitiveDuplicateNaturalKey() {
        FamiliaOlfativa familia = familia("Amaderada");
        perfumeRepository.saveAndFlush(new Perfume(NOMBRE, MARCA, false, "Original QA",
                familia, Genero.HOMBRE, ML, Concentracion.EDT, new BigDecimal("150000.00"),
                null, 5, false, false, null));

        DataIntegrityViolationException exception = assertThrows(
                DataIntegrityViolationException.class,
                () -> perfumeRepository.saveAndFlush(new Perfume(
                        NOMBRE.toLowerCase(Locale.ROOT), MARCA.toUpperCase(Locale.ROOT),
                        false, "Duplicado QA", familia, Genero.HOMBRE, ML,
                        Concentracion.EDT, new BigDecimal("160000.00"), null, 9,
                        false, false, null)),
                "PostgreSQL debe rechazar el duplicado case-insensitive de la clave natural");

        String message = exception.getMostSpecificCause() != null
                ? exception.getMostSpecificCause().getMessage()
                : exception.getMessage();
        assertTrue(message.contains(DUPLICATE_INDEX)
                        || message.toLowerCase(Locale.ROOT).contains("duplicate key"),
                "La violación debe provenir del índice único " + DUPLICATE_INDEX
                        + ", mensaje real=" + message);

        assertEquals(1, perfumeRepository.findSameProduct(NOMBRE, MARCA, ML).size(),
                "El duplicado no debe quedar persistido: solo la fila original");
    }

    @Test
    void apiCreateReturns409ForCaseInsensitiveDuplicate() throws Exception {
        long familiaId = familia("Amaderada").getId();

        mockMvc.perform(post("/api/admin/perfumes")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody(NOMBRE, MARCA, familiaId, "150000.00", 5)
                                .getBytes(StandardCharsets.UTF_8)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/admin/perfumes")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody(NOMBRE.toLowerCase(Locale.ROOT),
                                MARCA.toUpperCase(Locale.ROOT), familiaId, "140000.00", 2)
                                .getBytes(StandardCharsets.UTF_8)))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.mensaje")
                        .value("Ya existe un perfume con ese nombre, marca y presentación"));

        Long total = jdbcTemplate.queryForObject(
                "select count(*) from perfume where lower(nombre) = lower(?)"
                        + " and lower(marca) = lower(?) and presentacion_ml = ?",
                Long.class, NOMBRE, MARCA, ML);
        assertEquals(1L, total, "La API no debe persistir el duplicado");
        assertEquals(1, perfumeRepository.findSameProduct(NOMBRE, MARCA, ML).size(),
                "La API no debe persistir el duplicado");
    }

    private String createBody(String nombre, String marca, long familiaId, String precio,
            int stock) {
        return "{\"nombre\":\"" + nombre + "\",\"marca\":\"" + marca + "\","
                + "\"replica\":false,\"descripcion\":\"QA clave natural\","
                + "\"familiaId\":" + familiaId + ",\"genero\":\"HOMBRE\","
                + "\"presentacionMl\":" + ML + ",\"concentracion\":\"EDT\","
                + "\"precio\":" + precio + ",\"precioOferta\":null,\"stock\":" + stock + ","
                + "\"destacado\":false,\"nuevo\":false,\"piramideOlfativa\":null}";
    }

    private FamiliaOlfativa familia(String nombre) {
        return familiaOlfativaRepository.findAll().stream()
                .filter(familia -> familia.getNombre().equalsIgnoreCase(nombre))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No existe la familia olfativa de prueba '" + nombre + "'"));
    }

    private void deleteNaturalKey() {
        jdbcTemplate.update("delete from perfume where lower(nombre) = lower(?)"
                + " and lower(marca) = lower(?) and presentacion_ml = ?",
                NOMBRE, MARCA, ML);
    }
}
