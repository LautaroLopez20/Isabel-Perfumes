package com.isabelperfumes.transfer;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import com.isabelperfumes.catalog.Concentracion;
import com.isabelperfumes.catalog.Genero;
import com.isabelperfumes.catalog.Perfume;
import com.isabelperfumes.catalog.PerfumeRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.isabelperfumes.auth.AdminSessionIntegrationSupport;

/**
 * Upsert por clave natural dentro de un mismo archivo: la primera fila crea y
 * la segunda, con el mismo nombre + marca + presentación, actualiza. En la
 * base queda una sola fila con los valores de la última fila del archivo.
 */
class ImportUpsertIntegrationTest extends AdminSessionIntegrationSupport {

    private static final String HEADER =
            "id,nombre,marca,replica,descripcion,familia,genero,presentacion_ml,"
            + "concentracion,precio,precio_oferta,stock,destacado,nuevo,piramide_olfativa,imagenes";

    private static final String NOMBRE = "9pm QA";
    private static final String MARCA = "Afnan QA " + UUID.randomUUID();

    @Autowired
    private PerfumeRepository perfumeRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void removeQaPerfumes() {
        jdbcTemplate.update("delete from perfume where lower(marca) = lower(?)", MARCA);
    }

    @Test
    void sameProductTwiceInFileCreatesOnceThenUpdatesAndLeavesOneRow() throws Exception {
        String content = HEADER + "\n"
                + csvRow("", NOMBRE, MARCA, "false", "Primera versión",
                        "Amaderada", "HOMBRE", "100", "EDT", "$95.000,00", "", "3",
                        "false", "false", "Manzana y canela", "")
                + "\n"
                + csvRow("", NOMBRE, MARCA, "false", "Segunda versión",
                        "Amaderada", "HOMBRE", "100", "EDT", "$89.000,00", "", "11",
                        "true", "true", "Manzana, canela y ámbar", "")
                + "\n";
        MockMultipartFile file = new MockMultipartFile("file", "upsert-qa.csv", "text/csv",
                content.getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/admin/import/preview").file(file).session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].estado").value("CREAR"))
                .andExpect(jsonPath("$[1].estado").value("ACTUALIZAR"))
                .andExpect(jsonPath("$[1].mensaje").value(containsString("fila 2")));

        mockMvc.perform(multipart("/api/admin/import/commit").file(file).session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.creados").value(1))
                .andExpect(jsonPath("$.actualizados").value(1))
                .andExpect(jsonPath("$.errores", hasSize(0)));

        List<Perfume> matches = perfumeRepository.findSameProduct(NOMBRE, MARCA, 100);
        assertEquals(1, matches.size(), "La clave natural debe quedar una sola vez en la base");
        Perfume perfume = matches.get(0);
        assertEquals("Segunda versión", perfume.getDescripcion(),
                "La actualización debe dejar los datos de la última fila");
        assertEquals(0, perfume.getPrecio().compareTo(new BigDecimal("89000.00")));
        assertEquals(11, perfume.getStock());
        assertTrue(perfume.isDestacado());
        assertTrue(perfume.isNuevo());
        assertEquals(Genero.HOMBRE, perfume.getGenero());
        assertEquals(Concentracion.EDT, perfume.getConcentracion());

        Long total = jdbcTemplate.queryForObject(
                "select count(*) from perfume where lower(marca) = lower(?)", Long.class, MARCA);
        assertEquals(1L, total, "No debe quedar una fila duplicada de la misma presentación");
    }

    private static String csvRow(String... values) {
        return Arrays.stream(values)
                .map(value -> "\"" + value.replace("\"", "\"\"") + "\"")
                .collect(Collectors.joining(","));
    }
}
