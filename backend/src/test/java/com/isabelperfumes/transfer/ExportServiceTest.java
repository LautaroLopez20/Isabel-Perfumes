package com.isabelperfumes.transfer;

import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.springframework.data.domain.Sort;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.isabelperfumes.catalog.Concentracion;
import com.isabelperfumes.catalog.FamiliaOlfativa;
import com.isabelperfumes.catalog.Genero;
import com.isabelperfumes.catalog.Perfume;
import com.isabelperfumes.catalog.PerfumeRepository;
import com.isabelperfumes.imagen.Imagen;

class ExportServiceTest {

    private static final String IMAGEN_PRINCIPAL =
            "https://res.cloudinary.com/isabel/image/upload/aqua-di-gio-100ml.jpg";
    private static final String IMAGEN_DETALLE =
            "https://res.cloudinary.com/isabel/image/upload/aqua-di-gio-100ml-detalle.jpg";

    private static final String EXPECTED_CSV_HEADER =
            "id,nombre,marca,replica,descripcion,familia,genero,presentacion_ml,"
            + "concentracion,precio,precio_oferta,stock,destacado,nuevo,piramide_olfativa,imagenes";

    private final PerfumeRepository perfumeRepository = mock(PerfumeRepository.class);
    private final ExportService service = new ExportService(perfumeRepository);

    @BeforeEach
    void setUp() {
        Perfume aquaDiGio = perfume(1L, "Aqua Di Gió", "Giorgio Armani", false,
                "Eau de toilette cítrica y fresca", familia(1L, "Cítrica"), Genero.HOMBRE,
                100, Concentracion.EDT, new BigDecimal("15000.00"), new BigDecimal("12499.50"),
                12, true, false, "Bergamota, neroli y almizcle");
        aquaDiGio.getImagenes().add(new Imagen(aquaDiGio, IMAGEN_PRINCIPAL,
                "isabel/aqua-di-gio-100ml", 1, true));
        aquaDiGio.getImagenes().add(new Imagen(aquaDiGio, IMAGEN_DETALLE,
                "isabel/aqua-di-gio-100ml-detalle", 2, false));

        Perfume chanelN5 = perfume(2L, "Chanel N°5", "Chanel", false, null,
                familia(2L, "Floral"), Genero.MUJER, 50, Concentracion.EDP,
                new BigDecimal("8000.00"), null, 0, false, true,
                "Ylang-ylang, rosa y sándalo");

        when(perfumeRepository.findAll(any(Sort.class))).thenReturn(List.of(aquaDiGio, chanelN5));
    }

    private static FamiliaOlfativa familia(Long id, String nombre) {
        FamiliaOlfativa familia = new FamiliaOlfativa(nombre);
        familia.setId(id);
        return familia;
    }

    private static Perfume perfume(Long id, String nombre, String marca, boolean replica,
            String descripcion, FamiliaOlfativa familia, Genero genero, int presentacionMl,
            Concentracion concentracion, BigDecimal precio, BigDecimal precioOferta, int stock,
            boolean destacado, boolean nuevo, String piramideOlfativa) {
        Perfume perfume = new Perfume(nombre, marca, replica, descripcion, familia, genero,
                presentacionMl, concentracion, precio, precioOferta, stock, destacado, nuevo,
                piramideOlfativa);
        perfume.setId(id);
        return perfume;
    }

    @Test
    void exportJsonUsesSnakeCaseKeysAndFamiliaName() throws Exception {
        JsonNode root = new ObjectMapper().readTree(service.exportJson());

        assertTrue(root.isArray());
        assertEquals(2, root.size());

        JsonNode first = root.get(0);
        assertEquals(1L, first.get("id").asLong());
        assertEquals("Aqua Di Gió", first.get("nombre").asText());
        assertEquals("Giorgio Armani", first.get("marca").asText());
        assertFalse(first.get("replica").asBoolean());
        assertEquals("Cítrica", first.get("familia").asText());
        assertEquals("HOMBRE", first.get("genero").asText());
        assertEquals("EDT", first.get("concentracion").asText());
        assertTrue(first.has("presentacion_ml"));
        assertEquals(100, first.get("presentacion_ml").asInt());
        assertEquals(0, new BigDecimal(first.get("precio").asText())
                .compareTo(new BigDecimal("15000.00")));
        assertTrue(first.has("precio_oferta"));
        assertEquals(0, new BigDecimal(first.get("precio_oferta").asText())
                .compareTo(new BigDecimal("12499.50")));
        assertEquals(12, first.get("stock").asInt());
        assertTrue(first.get("destacado").asBoolean());
        assertFalse(first.get("nuevo").asBoolean());
        assertTrue(first.has("piramide_olfativa"));
        assertEquals("Bergamota, neroli y almizcle", first.get("piramide_olfativa").asText());
        assertEquals(2, first.get("imagenes").size());
        assertEquals(IMAGEN_PRINCIPAL, first.get("imagenes").get(0).asText());
        assertEquals(IMAGEN_DETALLE, first.get("imagenes").get(1).asText());

        // El contrato del export es snake_case: no deben aparecer las claves camelCase.
        assertFalse(first.has("presentacionMl"));
        assertFalse(first.has("precioOferta"));
        assertFalse(first.has("piramideOlfativa"));

        JsonNode second = root.get(1);
        assertEquals("Chanel N°5", second.get("nombre").asText());
        assertEquals("Floral", second.get("familia").asText());
        assertEquals(50, second.get("presentacion_ml").asInt());
        assertTrue(second.get("precio_oferta").isNull());
        assertTrue(second.get("descripcion").isNull());
        assertEquals(0, second.get("stock").asInt());
        assertTrue(second.get("nuevo").asBoolean());
        assertEquals(0, second.get("imagenes").size());
    }

    @Test
    void exportCsvWritesBomEsArPricesAndImagesJoinedWithSemicolon() throws Exception {
        String csv = new String(service.exportCsv(), StandardCharsets.UTF_8);

        assertTrue(csv.startsWith("\uFEFF"));
        List<String> lineas = csv.lines().toList();
        assertEquals(3, lineas.size());
        // La cabecera es una fila CSV real de 16 columnas, no una única celda con la List.
        assertEquals(EXPECTED_CSV_HEADER, lineas.get(0).substring(1));
        assertTrue(lineas.get(1).contains("\"15.000,00\""));
        assertTrue(lineas.get(1).contains("\"12.499,50\""));
        assertTrue(lineas.get(1).contains(IMAGEN_PRINCIPAL + ";" + IMAGEN_DETALLE));
        assertTrue(lineas.get(2).contains("\"8.000,00\""));

        try (CSVParser parser = CSVFormat.DEFAULT.parse(new StringReader(csv.substring(1)))) {
            List<CSVRecord> records = parser.getRecords();
            assertEquals(3, records.size());
            assertEquals(16, records.get(0).size());
            assertEquals("presentacion_ml", records.get(0).get(7));
            assertEquals("precio_oferta", records.get(0).get(10));
            assertEquals("piramide_olfativa", records.get(0).get(14));

            CSVRecord primera = records.get(1);
            assertEquals("Aqua Di Gió", primera.get(1));
            assertEquals("Giorgio Armani", primera.get(2));
            assertEquals("false", primera.get(3));
            assertEquals("Cítrica", primera.get(5));
            assertEquals("HOMBRE", primera.get(6));
            assertEquals("100", primera.get(7));
            assertEquals("EDT", primera.get(8));
            assertEquals("15.000,00", primera.get(9));
            assertEquals("12.499,50", primera.get(10));
            assertEquals("12", primera.get(11));
            assertEquals("Bergamota, neroli y almizcle", primera.get(14));
            assertEquals(IMAGEN_PRINCIPAL + ";" + IMAGEN_DETALLE, primera.get(15));

            CSVRecord segunda = records.get(2);
            assertEquals("Chanel N°5", segunda.get(1));
            assertEquals("8.000,00", segunda.get(9));
            assertEquals("", segunda.get(10));
            assertEquals("0", segunda.get(11));
            assertEquals("Ylang-ylang, rosa y sándalo", segunda.get(14));
            assertEquals("", segunda.get(15));
        }
    }

    @Test
    void formatArsGroupsThousandsUsesCommaDecimalAndRoundsHalfUp() {
        assertEquals("15.000,00", ExportService.formatArs(new BigDecimal("15000")));
        assertEquals("12.499,50", ExportService.formatArs(new BigDecimal("12499.5")));
        assertEquals("12.499,51", ExportService.formatArs(new BigDecimal("12499.505")));
        assertEquals("1.234.567,89", ExportService.formatArs(new BigDecimal("1234567.891")));
        assertEquals("-5.000,00", ExportService.formatArs(new BigDecimal("-5000")));
        assertEquals("0,00", ExportService.formatArs(BigDecimal.ZERO));
        assertEquals("", ExportService.formatArs(null));
    }

    @Test
    void exportReadsCatalogOrderedByIdForStableOutput() {
        service.exportJson();

        ArgumentCaptor<Sort> captor = ArgumentCaptor.forClass(Sort.class);
        verify(perfumeRepository).findAll(captor.capture());
        Sort.Order order = captor.getValue().getOrderFor("id");
        assertEquals("id", order.getProperty());
        assertEquals(Sort.Direction.ASC, order.getDirection());
    }
}
