package com.isabelperfumes.transfer;

import java.io.StringReader;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.isabelperfumes.AbstractIntegrationTest;
import com.isabelperfumes.catalog.Concentracion;
import com.isabelperfumes.catalog.FamiliaOlfativa;
import com.isabelperfumes.catalog.FamiliaOlfativaRepository;
import com.isabelperfumes.catalog.Genero;
import com.isabelperfumes.catalog.Perfume;
import com.isabelperfumes.catalog.PerfumeRepository;
import com.isabelperfumes.imagen.Imagen;
import com.isabelperfumes.imagen.ImagenRepository;
import com.isabelperfumes.transfer.dto.ImportCommitResponse;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Round-trip real contra PostgreSQL: dos perfumes con precios NUMERIC(12,2),
 * flags y enums se exportan a JSON y CSV, se vacía el catálogo dentro de la
 * transacción del test, se reimportan las filas exportadas y se comparan
 * campo a campo. Las imágenes no se importan.
 */
@Transactional
class ExportImportRoundTripIntegrationTest extends AbstractIntegrationTest {

    private static final String IMAGEN_PRINCIPAL =
            "https://res.cloudinary.com/isabel/image/upload/roundtrip-sauvage-qa.jpg";
    private static final String IMAGEN_DETALLE =
            "https://res.cloudinary.com/isabel/image/upload/roundtrip-sauvage-qa-detalle.jpg";

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private PerfumeRepository perfumeRepository;

    @Autowired
    private FamiliaOlfativaRepository familiaOlfativaRepository;

    @Autowired
    private ImagenRepository imagenRepository;

    @Autowired
    private ExportService exportService;

    @Autowired
    private ImportService importService;

    @Test
    void jsonExportReimportedIntoEmptyCatalogPreservesEveryFieldAndDropsImages()
            throws Exception {
        seedTwoPerfumes();

        String rawExport = new String(exportService.exportJson(), StandardCharsets.UTF_8);
        JsonNode exportedRows = objectMapper.readTree(rawExport);
        assertEquals(2, exportedRows.size(), "El catálogo a exportar debe tener 2 perfumes");
        JsonNode sauvageNode = findByNombre(exportedRows, "Sauvage QA");
        JsonNode goodGirlNode = findByNombre(exportedRows, "Good Girl QA");
        assertNotNull(sauvageNode.get("id"), "El JSON de export debe incluir el id como referencia");
        assertEquals(2, sauvageNode.get("imagenes").size(),
                "El JSON de export debe incluir las URLs de las imágenes");
        assertEquals(IMAGEN_PRINCIPAL, sauvageNode.get("imagenes").get(0).asText());
        assertEquals(IMAGEN_DETALLE, sauvageNode.get("imagenes").get(1).asText());

        // Restaurar en un catálogo vacío: se quita el id (la clave natural manda)
        // y las imágenes (nunca se importan).
        for (JsonNode row : exportedRows) {
            ObjectNode object = (ObjectNode) row;
            object.remove("id");
            object.remove("imagenes");
        }
        perfumeRepository.deleteAll();
        perfumeRepository.flush();
        assertEquals(0, perfumeRepository.count(), "El catálogo debe quedar vacío antes de importar");
        assertEquals(0, imagenRepository.count(), "Las imágenes deben haberse borrado con el catálogo");

        MockMultipartFile file = new MockMultipartFile("file", "perfumes.json",
                "application/json", objectMapper.writeValueAsBytes(exportedRows));

        ImportCommitResponse response = importService.commit(file);

        assertEquals(2, response.creados(),
                "Las dos filas del export deben crearse; errores=" + response.errores());
        assertEquals(0, response.actualizados());
        assertTrue(response.errores().isEmpty(), "La reimportación no debe reportar errores");

        List<Perfume> restored = perfumeRepository.findAll(Sort.by("id"));
        assertEquals(2, restored.size());
        assertPerfumeMatchesJson(sauvageNode, findByName(restored, "Sauvage QA"));
        assertPerfumeMatchesJson(goodGirlNode, findByName(restored, "Good Girl QA"));
        assertEquals(0, imagenRepository.count(),
                "La importación no debe recrear imágenes");
    }

    @Test
    void csvExportReimportedIntoEmptyCatalogPreservesEveryFieldAndDropsImages() throws Exception {
        seedTwoPerfumes();

        String csv = new String(exportService.exportCsv(), StandardCharsets.UTF_8);
        assertTrue(csv.startsWith("\uFEFF"), "El CSV debe incluir BOM UTF-8 para Excel");

        List<CSVRecord> records;
        try (CSVParser parser = CSVFormat.DEFAULT.parse(new StringReader(csv.substring(1)))) {
            records = parser.getRecords();
        }
        assertEquals(3, records.size(), "Cabecera + 2 perfumes");
        assertEquals(16, records.get(0).size(), "El CSV export debe tener 16 columnas");

        CSVRecord sauvageRow = findRecord(records, "Sauvage QA");
        CSVRecord goodGirlRow = findRecord(records, "Good Girl QA");
        assertEquals(IMAGEN_PRINCIPAL + ";" + IMAGEN_DETALLE, sauvageRow.get(15),
                "El CSV de export debe incluir las imágenes como referencia");
        assertEquals("150.000,00", sauvageRow.get(9),
                "El precio exportado debe usar formato es-AR");
        assertEquals("125.000,50", sauvageRow.get(10));

        // CSV listo para reimportar: id vacío (upsert por clave natural) e
        // imágenes vacías (no se importan).
        StringWriter writer = new StringWriter();
        try (CSVPrinter printer = new CSVPrinter(writer, CSVFormat.DEFAULT)) {
            printer.printRecord(cells(records.get(0)).toArray());
            for (int i = 1; i < records.size(); i++) {
                List<String> row = cells(records.get(i));
                row.set(0, "");
                row.set(15, "");
                printer.printRecord(row.toArray());
            }
        }

        perfumeRepository.deleteAll();
        perfumeRepository.flush();
        assertEquals(0, perfumeRepository.count(), "El catálogo debe quedar vacío antes de importar");
        assertEquals(0, imagenRepository.count(), "Las imágenes deben haberse borrado con el catálogo");

        MockMultipartFile file = new MockMultipartFile("file", "perfumes.csv", "text/csv",
                writer.toString().getBytes(StandardCharsets.UTF_8));
        ImportCommitResponse response = importService.commit(file);

        assertEquals(2, response.creados(), "Las dos filas del export deben crearse");
        assertEquals(0, response.actualizados());
        assertTrue(response.errores().isEmpty(), "La reimportación no debe reportar errores");

        List<Perfume> restored = perfumeRepository.findAll(Sort.by("id"));
        assertEquals(2, restored.size());
        assertPerfumeMatchesCsv(sauvageRow, findByName(restored, "Sauvage QA"));
        assertPerfumeMatchesCsv(goodGirlRow, findByName(restored, "Good Girl QA"));
        assertEquals(0, imagenRepository.count(),
                "La importación no debe recrear imágenes");
    }

    private void seedTwoPerfumes() {
        perfumeRepository.deleteAll();
        perfumeRepository.flush();

        FamiliaOlfativa citrica = familia("Cítrica");
        FamiliaOlfativa floral = familia("Floral");

        Perfume sauvage = new Perfume("Sauvage QA", "Dior QA", false,
                "Fragancia amaderada fresca", citrica, Genero.HOMBRE, 100,
                Concentracion.EDP, new BigDecimal("150000.00"),
                new BigDecimal("125000.50"), 12, true, false,
                "Bergamota, pimienta y ambroxan");
        sauvage.getImagenes().add(new Imagen(sauvage, IMAGEN_PRINCIPAL,
                "isabel/roundtrip-sauvage-qa", 1, true));
        sauvage.getImagenes().add(new Imagen(sauvage, IMAGEN_DETALLE,
                "isabel/roundtrip-sauvage-qa-detalle", 2, false));

        Perfume goodGirl = new Perfume("Good Girl QA", "Carolina Herrera QA", true,
                null, floral, Genero.MUJER, 80, Concentracion.EDP,
                new BigDecimal("90000.00"), null, 0, false, true, null);

        perfumeRepository.saveAll(List.of(sauvage, goodGirl));
        perfumeRepository.flush();
    }

    private FamiliaOlfativa familia(String nombre) {
        return familiaOlfativaRepository.findAll().stream()
                .filter(familia -> familia.getNombre().equalsIgnoreCase(nombre))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No existe la familia olfativa de prueba '" + nombre + "'"));
    }

    private static JsonNode findByNombre(JsonNode rows, String nombre) {
        for (JsonNode row : rows) {
            if (nombre.equals(row.get("nombre").asText())) {
                return row;
            }
        }
        throw new AssertionError("No se encontró la fila exportada de '" + nombre + "'");
    }

    private static Perfume findByName(List<Perfume> perfumes, String nombre) {
        return perfumes.stream()
                .filter(perfume -> perfume.getNombre().equals(nombre))
                .findFirst()
                .orElseThrow(() -> new AssertionError(
                        "No se reimportó el perfume '" + nombre + "'"));
    }

    private static CSVRecord findRecord(List<CSVRecord> records, String nombre) {
        return records.stream()
                .filter(record -> record.get(1).equals(nombre))
                .findFirst()
                .orElseThrow(() -> new AssertionError(
                        "No se encontró la fila CSV de '" + nombre + "'"));
    }

    private static List<String> cells(CSVRecord record) {
        List<String> cells = new ArrayList<>();
        for (String cell : record) {
            cells.add(cell);
        }
        return cells;
    }

    private void assertPerfumeMatchesJson(JsonNode exported, Perfume restored) {
        assertEquals(exported.get("nombre").asText(), restored.getNombre());
        assertEquals(exported.get("marca").asText(), restored.getMarca());
        assertEquals(exported.get("replica").asBoolean(), restored.isReplica());
        assertOptionalText(exported.get("descripcion"), restored.getDescripcion(), "descripcion");
        assertEquals(exported.get("familia").asText(),
                restored.getFamiliaOlfativa().getNombre());
        assertEquals(exported.get("genero").asText(), restored.getGenero().name());
        assertEquals(exported.get("presentacion_ml").asInt(), restored.getPresentacionMl());
        if (exported.get("concentracion").isNull()) {
            assertNull(restored.getConcentracion());
        } else {
            assertEquals(exported.get("concentracion").asText(),
                    restored.getConcentracion().name());
        }
        assertEquals(0, new BigDecimal(exported.get("precio").asText())
                .compareTo(restored.getPrecio()), "El precio debe conservarse al centavo");
        if (exported.get("precio_oferta").isNull()) {
            assertNull(restored.getPrecioOferta());
        } else {
            assertEquals(0, new BigDecimal(exported.get("precio_oferta").asText())
                    .compareTo(restored.getPrecioOferta()));
        }
        assertEquals(exported.get("stock").asInt(), restored.getStock());
        assertEquals(exported.get("destacado").asBoolean(), restored.isDestacado());
        assertEquals(exported.get("nuevo").asBoolean(), restored.isNuevo());
        assertOptionalText(exported.get("piramide_olfativa"),
                restored.getPiramideOlfativa(), "piramide_olfativa");
    }

    private void assertPerfumeMatchesCsv(CSVRecord exported, Perfume restored) {
        assertEquals(exported.get(1), restored.getNombre());
        assertEquals(exported.get(2), restored.getMarca());
        assertEquals(Boolean.parseBoolean(exported.get(3)), restored.isReplica());
        assertOptionalText(exported.get(4), restored.getDescripcion(), "descripcion");
        assertEquals(exported.get(5), restored.getFamiliaOlfativa().getNombre());
        assertEquals(exported.get(6), restored.getGenero().name());
        assertEquals(Integer.parseInt(exported.get(7)), restored.getPresentacionMl());
        if (exported.get(8).isEmpty()) {
            assertNull(restored.getConcentracion());
        } else {
            assertEquals(exported.get(8), restored.getConcentracion().name());
        }
        assertEquals(0, ImportValues.parsePrice(exported.get(9))
                .compareTo(restored.getPrecio()), "El precio es-AR debe conservarse al centavo");
        if (exported.get(10).isEmpty()) {
            assertNull(restored.getPrecioOferta());
        } else {
            assertEquals(0, ImportValues.parsePrice(exported.get(10))
                    .compareTo(restored.getPrecioOferta()));
        }
        assertEquals(Integer.parseInt(exported.get(11)), restored.getStock());
        assertEquals(Boolean.parseBoolean(exported.get(12)), restored.isDestacado());
        assertEquals(Boolean.parseBoolean(exported.get(13)), restored.isNuevo());
        assertOptionalText(exported.get(14), restored.getPiramideOlfativa(),
                "piramide_olfativa");
    }

    private static void assertOptionalText(JsonNode exported, String actual, String field) {
        if (exported == null || exported.isNull()) {
            assertNull(actual, field + " debe quedar null");
        } else {
            assertEquals(exported.asText(), actual);
        }
    }

    private static void assertOptionalText(String exported, String actual, String field) {
        if (exported == null || exported.isEmpty()) {
            assertNull(actual, field + " debe quedar null");
        } else {
            assertEquals(exported, actual);
        }
    }
}
