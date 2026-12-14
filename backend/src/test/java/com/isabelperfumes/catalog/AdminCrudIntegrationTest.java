package com.isabelperfumes.catalog;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.isabelperfumes.auth.AdminSessionIntegrationSupport;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * CRUD completo del admin con sesión HTTP real: crear, editar, cambiar stock,
 * cambiar etiquetas, borrar y verificar que las métricas acompañan cada paso.
 */
class AdminCrudIntegrationTest extends AdminSessionIntegrationSupport {

    private static final String NOMBRE = "Sauvage QA " + UUID.randomUUID();
    private static final String MARCA = "QA CRUD " + UUID.randomUUID();

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private FamiliaOlfativaRepository familiaOlfativaRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void removeQaPerfumes() {
        jdbcTemplate.update("delete from perfume where lower(marca) = lower(?)", MARCA);
    }

    @Test
    void createEditStockLabelsDeleteAndMetricsStayCoherent() throws Exception {
        long familiaId = familiaId("Cítrica");
        JsonNode baseline = metricas();

        // 1. Crear: 201 y stock 0 (agotado).
        MvcResult createdResult = mockMvc.perform(post("/api/admin/perfumes")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(perfumeBody(NOMBRE, MARCA, familiaId, "Creado por QA",
                                "HOMBRE", "EDT", "150000.00", null, 0, false, false)))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.nombre").value(NOMBRE))
                .andExpect(jsonPath("$.marca").value(MARCA))
                .andExpect(jsonPath("$.familiaNombre").value("Cítrica"))
                .andExpect(jsonPath("$.presentacionMl").value(100))
                .andExpect(jsonPath("$.precio").value(150000.00))
                .andExpect(jsonPath("$.stock").value(0))
                .andExpect(jsonPath("$.conFoto").value(false))
                .andReturn();
        long id = objectMapper.readTree(
                        createdResult.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .get("id").asLong();

        JsonNode afterCreate = metricas();
        assertEquals(baseline.get("totalPerfumes").asLong() + 1,
                afterCreate.get("totalPerfumes").asLong(),
                "Crear un perfume debe sumar 1 al total");
        assertEquals(baseline.get("agotados").asLong() + 1,
                afterCreate.get("agotados").asLong(),
                "Un perfume con stock 0 debe sumar 1 a agotados");
        assertEquals(baseline.get("totalUnidades").asLong(),
                afterCreate.get("totalUnidades").asLong(),
                "Stock 0 no cambia el total de unidades");

        // 2. Editar: 200 y los cambios se leen de vuelta por GET.
        mockMvc.perform(put("/api/admin/perfumes/" + id)
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(perfumeBody(NOMBRE, MARCA, familiaId, "Editado por QA",
                                "MUJER", "PARFUM", "189999.99", null, 4, true, false)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descripcion").value("Editado por QA"))
                .andExpect(jsonPath("$.genero").value("MUJER"))
                .andExpect(jsonPath("$.concentracion").value("PARFUM"))
                .andExpect(jsonPath("$.precio").value(189999.99))
                .andExpect(jsonPath("$.stock").value(4))
                .andExpect(jsonPath("$.destacado").value(true));

        mockMvc.perform(get("/api/admin/perfumes/" + id).session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value(NOMBRE))
                .andExpect(jsonPath("$.marca").value(MARCA))
                .andExpect(jsonPath("$.descripcion").value("Editado por QA"))
                .andExpect(jsonPath("$.precio").value(189999.99))
                .andExpect(jsonPath("$.stock").value(4));

        JsonNode afterEdit = metricas();
        assertEquals(baseline.get("totalPerfumes").asLong() + 1,
                afterEdit.get("totalPerfumes").asLong(),
                "Editar no cambia el total de perfumes");
        assertEquals(baseline.get("agotados").asLong(),
                afterEdit.get("agotados").asLong(),
                "Pasar el stock a 4 saca el perfume de agotados");
        assertEquals(baseline.get("totalUnidades").asLong() + 4,
                afterEdit.get("totalUnidades").asLong(),
                "Las unidades deben reflejar el stock 4");

        // 3. PATCH stock: 200 y métricas recalculadas.
        mockMvc.perform(patch("/api/admin/perfumes/" + id + "/stock")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stock\":7}".getBytes(StandardCharsets.UTF_8)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stock").value(7))
                .andExpect(jsonPath("$.nombre").value(NOMBRE));

        JsonNode afterStock = metricas();
        assertEquals(baseline.get("totalUnidades").asLong() + 7,
                afterStock.get("totalUnidades").asLong(),
                "El PATCH de stock debe actualizar el total de unidades");
        assertEquals(baseline.get("agotados").asLong(),
                afterStock.get("agotados").asLong(),
                "Con stock 7 el perfume sigue disponible");

        // 4. PATCH etiquetas: toggles manuales sin tocar el resto.
        mockMvc.perform(patch("/api/admin/perfumes/" + id + "/etiquetas")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"destacado\":true,\"nuevo\":true}"
                                .getBytes(StandardCharsets.UTF_8)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.destacado").value(true))
                .andExpect(jsonPath("$.nuevo").value(true))
                .andExpect(jsonPath("$.stock").value(7))
                .andExpect(jsonPath("$.precio").value(189999.99));

        // 5. Borrar: 204 y la ficha deja de existir (404 JSON).
        mockMvc.perform(delete("/api/admin/perfumes/" + id).session(adminSession))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/admin/perfumes/" + id).session(adminSession))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensaje").value("Perfume no encontrado"));

        JsonNode afterDelete = metricas();
        assertEquals(baseline.get("totalPerfumes").asLong(),
                afterDelete.get("totalPerfumes").asLong(),
                "Borrar debe devolver el total a la línea base");
        assertEquals(baseline.get("agotados").asLong(),
                afterDelete.get("agotados").asLong(),
                "Borrar debe devolver los agotados a la línea base");
        assertEquals(baseline.get("totalUnidades").asLong(),
                afterDelete.get("totalUnidades").asLong(),
                "Borrar debe devolver las unidades a la línea base");
    }

    private JsonNode metricas() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/admin/metricas").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn();
        return objectMapper.readTree(
                result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private String perfumeBody(String nombre, String marca, long familiaId, String descripcion,
            String genero, String concentracion, String precio, String precioOferta,
            int stock, boolean destacado, boolean nuevo) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("nombre", nombre);
        body.put("marca", marca);
        body.put("replica", false);
        body.put("descripcion", descripcion);
        body.put("familiaId", familiaId);
        body.put("genero", genero);
        body.put("presentacionMl", 100);
        body.put("concentracion", concentracion);
        body.put("precio", new java.math.BigDecimal(precio));
        body.put("precioOferta", precioOferta == null
                ? null : new java.math.BigDecimal(precioOferta));
        body.put("stock", stock);
        body.put("destacado", destacado);
        body.put("nuevo", nuevo);
        body.put("piramideOlfativa", "Bergamota y cedro");
        return objectMapper.writeValueAsString(body);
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
