package com.isabelperfumes.transfer;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

import com.isabelperfumes.catalog.Concentracion;
import com.isabelperfumes.catalog.FamiliaOlfativa;
import com.isabelperfumes.catalog.FamiliaOlfativaRepository;
import com.isabelperfumes.catalog.Genero;
import com.isabelperfumes.catalog.Perfume;
import com.isabelperfumes.catalog.PerfumeRepository;
import com.isabelperfumes.imagen.Imagen;
import com.isabelperfumes.imagen.ImagenRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
 * Flujo HTTP real de importación: la preview reporta estados sin escribir y
 * el commit persiste solo las filas válidas, reportando los errores por fila.
 * Las imágenes del perfume existente no se tocan.
 */
class ImportCommitIntegrationTest extends AdminSessionIntegrationSupport {

    private static final String HEADER =
            "id,nombre,marca,replica,descripcion,familia,genero,presentacion_ml,"
            + "concentracion,precio,precio_oferta,stock,destacado,nuevo,piramide_olfativa,imagenes";

    private static final String MARCA = "QA Import " + UUID.randomUUID();
    private static final String IMAGEN_EXISTENTE =
            "https://res.cloudinary.com/isabel/image/upload/sauvage-original-qa.jpg";

    @Autowired
    private PerfumeRepository perfumeRepository;

    @Autowired
    private FamiliaOlfativaRepository familiaOlfativaRepository;

    @Autowired
    private ImagenRepository imagenRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Perfume existing;

    @BeforeEach
    void createExistingPerfumeWithImage() {
        removeQaPerfumes();
        FamiliaOlfativa familia = familia("Cítrica");
        existing = new Perfume("Sauvage EDP QA", MARCA, false, "Descripción original QA",
                familia, Genero.HOMBRE, 100, Concentracion.EDP, new BigDecimal("99999.00"),
                null, 5, false, false, "Bergamota original");
        existing.getImagenes().add(new Imagen(existing, IMAGEN_EXISTENTE,
                "isabel/sauvage-original-qa", 1, true));
        existing = perfumeRepository.saveAndFlush(existing);
    }

    @AfterEach
    void removeQaPerfumes() {
        jdbcTemplate.update("delete from perfume where lower(marca) = lower(?)", MARCA);
    }

    @Test
    void previewReportsMixedStatusesWithoutWritingAndCommitPersistsOnlyValidRows()
            throws Exception {
        MockMultipartFile file = mixedCsv();

        // Preview obligatoria: 3 filas con estado ACTUALIZAR, CREAR y ERROR.
        mockMvc.perform(multipart("/api/admin/import/preview").file(file).session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].fila").value(2))
                .andExpect(jsonPath("$[0].estado").value("ACTUALIZAR"))
                .andExpect(jsonPath("$[1].fila").value(3))
                .andExpect(jsonPath("$[1].estado").value("CREAR"))
                .andExpect(jsonPath("$[1].datos.nombre").value("Good Girl QA"))
                .andExpect(jsonPath("$[1].datos.presentacionMl").value(80))
                .andExpect(jsonPath("$[1].datos.familia").value("Floral"))
                .andExpect(jsonPath("$[2].fila").value(4))
                .andExpect(jsonPath("$[2].estado").value("ERROR"))
                .andExpect(jsonPath("$[2].mensaje").value(containsString("stock")));

        // La preview no escribe: no crea la fila válida ni actualiza la existente.
        assertTrue(perfumeRepository.findSameProduct("Good Girl QA", MARCA, 80).isEmpty(),
                "La preview no debe crear perfumes");
        Perfume afterPreview = perfumeRepository.findById(existing.getId()).orElseThrow();
        assertEquals(0, afterPreview.getPrecio().compareTo(new BigDecimal("99999.00")),
                "La preview no debe modificar el precio del perfume existente");
        assertEquals("Descripción original QA", afterPreview.getDescripcion(),
                "La preview no debe modificar la descripción del perfume existente");
        assertEquals(1, imagenRepository.findByPerfumeIdOrderByOrdenAsc(existing.getId()).size(),
                "La preview no debe tocar las imágenes");

        // Commit con el mismo archivo: se revalida y persiste solo lo válido.
        mockMvc.perform(multipart("/api/admin/import/commit").file(file).session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.creados").value(1))
                .andExpect(jsonPath("$.actualizados").value(1))
                .andExpect(jsonPath("$.errores", hasSize(1)))
                .andExpect(jsonPath("$.errores[0].fila").value(4))
                .andExpect(jsonPath("$.errores[0].mensaje").value(containsString("stock")));

        // La fila válida se creó con los valores del archivo.
        List<Perfume> created = perfumeRepository.findSameProduct("Good Girl QA", MARCA, 80);
        assertEquals(1, created.size(), "La fila válida debe quedar persistida exactamente una vez");
        Perfume goodGirl = created.get(0);
        assertEquals(0, goodGirl.getPrecio().compareTo(new BigDecimal("180000.00")));
        assertEquals(4, goodGirl.getStock());
        assertEquals(Genero.MUJER, goodGirl.getGenero());
        assertEquals(Concentracion.EDP, goodGirl.getConcentracion());
        assertTrue(goodGirl.isReplica());
        assertTrue(goodGirl.isNuevo());
        assertTrue(imagenRepository.findByPerfumeIdOrderByOrdenAsc(goodGirl.getId()).isEmpty(),
                "La importación no debe crear imágenes");

        // La fila existente se actualizó con los valores de la fila 2.
        Perfume updated = perfumeRepository.findById(existing.getId()).orElseThrow();
        assertEquals(0, updated.getPrecio().compareTo(new BigDecimal("150000.00")));
        assertEquals(0, updated.getPrecioOferta().compareTo(new BigDecimal("125000.50")));
        assertEquals(9, updated.getStock());
        assertEquals("Actualizada por import", updated.getDescripcion());
        assertTrue(updated.isDestacado());
        assertEquals(1, imagenRepository.findByPerfumeIdOrderByOrdenAsc(existing.getId()).size(),
                "Al actualizar por import no se deben borrar ni agregar imágenes");
        assertEquals(IMAGEN_EXISTENTE,
                imagenRepository.findByPerfumeIdOrderByOrdenAsc(existing.getId()).get(0).getUrl());

        // La fila con error no se persistió y solo quedan las 2 filas válidas.
        assertTrue(perfumeRepository.findSameProduct("Broken QA", MARCA, 50).isEmpty(),
                "La fila con stock negativo no debe importarse");
        Long total = jdbcTemplate.queryForObject(
                "select count(*) from perfume where lower(marca) = lower(?)", Long.class, MARCA);
        assertEquals(2L, total, "Solo deben existir las dos filas válidas de la marca QA");
    }

    private MockMultipartFile mixedCsv() {
        String updateRow = csvRow("", "Sauvage EDP QA", MARCA, "no", "Actualizada por import",
                "Cítrica", "HOMBRE", "100", "EDP", "$150.000,00", "$125.000,50", "9",
                "sí", "0", "Bergamota, pimienta y ambroxan",
                "https://res.cloudinary.com/isabel/image/upload/importada-qa.jpg");
        String createRow = csvRow("", "Good Girl QA", MARCA, "1", "Fragancia dulce",
                "Floral", "MUJER", "80", "EDP", "$180.000,00", "", "4",
                "false", "si", "Almendra, café y nardos",
                "https://res.cloudinary.com/isabel/image/upload/importada-qa.jpg");
        String errorRow = csvRow("", "Broken QA", MARCA, "false", "Fila con stock inválido",
                "Cítrica", "UNISEX", "50", "EDT", "$50.000,00", "", "-1",
                "false", "false", "", "");
        String content = HEADER + "\n" + updateRow + "\n" + createRow + "\n" + errorRow + "\n";
        return new MockMultipartFile("file", "mixto-qa.csv", "text/csv",
                content.getBytes(StandardCharsets.UTF_8));
    }

    private static String csvRow(String... values) {
        return Arrays.stream(values)
                .map(value -> "\"" + value.replace("\"", "\"\"") + "\"")
                .collect(Collectors.joining(","));
    }

    private FamiliaOlfativa familia(String nombre) {
        return familiaOlfativaRepository.findAll().stream()
                .filter(familia -> familia.getNombre().equalsIgnoreCase(nombre))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No existe la familia olfativa de prueba '" + nombre + "'"));
    }
}
