package com.isabelperfumes.catalog;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.isabelperfumes.auth.AdminSessionIntegrationSupport;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Contrato de errores de la API del admin: cada rechazo responde con el status
 * esperado, content-type JSON y un cuerpo con {@code status} + {@code mensaje}
 * en español (nunca HTML ni un cuerpo vacío). Cubre validación de negocio al
 * crear (oferta, stock, familia), 404 de ficha inexistente y 409 por clave
 * natural repetida.
 */
class ApiErrorContractIntegrationTest extends AdminSessionIntegrationSupport {

    private static final String NOMBRE = "Light Blue QA " + UUID.randomUUID();
    private static final String MARCA = "QA Error Contract " + UUID.randomUUID();
    private static final long FAMILIA_INEXISTENTE = 999999999L;
    private static final long PERFUME_INEXISTENTE = 999999999L;

    @Autowired
    private FamiliaOlfativaRepository familiaOlfativaRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void removeQaPerfumes() {
        jdbcTemplate.update("delete from perfume where lower(marca) = lower(?)", MARCA);
    }

    @Test
    void createWithOfferPriceGreaterOrEqualToPriceReturns400WithErrorBody() throws Exception {
        long familiaId = familiaId("Cítrica");

        // Precio de oferta igual al precio (borde de la regla >=).
        mockMvc.perform(post("/api/admin/perfumes")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(familiaId, "150000.00", "150000.00", 5)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.mensaje")
                        .value("El precio de oferta debe ser menor al precio"));

        // Precio de oferta mayor al precio.
        mockMvc.perform(post("/api/admin/perfumes")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(familiaId, "150000.00", "199999.99", 5)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.mensaje")
                        .value("El precio de oferta debe ser menor al precio"));
    }

    @Test
    void createWithNegativeStockReturns400WithErrorBody() throws Exception {
        mockMvc.perform(post("/api/admin/perfumes")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(familiaId("Cítrica"), "150000.00", null, -1)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.mensaje").value("El stock no puede ser negativo"));
    }

    @Test
    void createWithUnknownFamiliaIdReturns400WithErrorBody() throws Exception {
        mockMvc.perform(post("/api/admin/perfumes")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(FAMILIA_INEXISTENTE, "150000.00", null, 5)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.mensaje").value("La familia olfativa indicada no existe"));
    }

    @Test
    void getUnknownPerfumeReturns404WithErrorBody() throws Exception {
        mockMvc.perform(get("/api/admin/perfumes/" + PERFUME_INEXISTENTE)
                        .session(adminSession))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensaje").value("Perfume no encontrado"));
    }

    @Test
    void createWithDuplicateNaturalKeyReturns409WithErrorBody() throws Exception {
        long familiaId = familiaId("Cítrica");

        // Primera creación válida: 201 con la clave natural.
        mockMvc.perform(post("/api/admin/perfumes")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(familiaId, "150000.00", null, 5)))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.nombre").value(NOMBRE));

        // Repetir nombre + marca + presentación: 409 y ningún perfume duplicado.
        mockMvc.perform(post("/api/admin/perfumes")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(familiaId, "120000.00", null, 8)))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.mensaje")
                        .value("Ya existe un perfume con ese nombre, marca y presentación"));

        Integer duplicados = jdbcTemplate.queryForObject(
                "select count(*) from perfume where lower(marca) = lower(?)"
                        + " and lower(nombre) = lower(?) and presentacion_ml = 100",
                Integer.class, MARCA, NOMBRE);
        assertEquals(1, duplicados,
                "El 409 no debe haber creado un perfume duplicado");
    }

    private String body(long familiaId, String precio, String precioOferta, int stock)
            throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("nombre", NOMBRE);
        body.put("marca", MARCA);
        body.put("replica", false);
        body.put("descripcion", "Creado por QA para validar el contrato de errores");
        body.put("familiaId", familiaId);
        body.put("genero", "MUJER");
        body.put("presentacionMl", 100);
        body.put("concentracion", "EDT");
        body.put("precio", new BigDecimal(precio));
        body.put("precioOferta", precioOferta == null ? null : new BigDecimal(precioOferta));
        body.put("stock", stock);
        body.put("destacado", false);
        body.put("nuevo", false);
        body.put("piramideOlfativa", "Manzana verde y bambú");
        return new ObjectMapper().writeValueAsString(body);
    }

    private long familiaId(String nombre) {
        return familiaOlfativaRepository.findAll().stream()
                .filter(familia -> familia.getNombre().equalsIgnoreCase(nombre))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No existe la familia olfativa de prueba '" + nombre + "'"))
                .getId();
    }
}
