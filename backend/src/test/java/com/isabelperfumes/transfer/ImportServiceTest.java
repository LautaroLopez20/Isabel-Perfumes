package com.isabelperfumes.transfer;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.isabelperfumes.catalog.Concentracion;
import com.isabelperfumes.catalog.FamiliaOlfativa;
import com.isabelperfumes.catalog.FamiliaOlfativaRepository;
import com.isabelperfumes.catalog.Genero;
import com.isabelperfumes.catalog.Perfume;
import com.isabelperfumes.catalog.PerfumeRepository;
import com.isabelperfumes.transfer.dto.ImportCommitResponse;
import com.isabelperfumes.transfer.dto.ImportRowResponse;
import com.isabelperfumes.transfer.dto.ImportRowStatus;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ImportServiceTest {

    private static final String HEADER =
            "id,nombre,marca,replica,descripcion,familia,genero,presentacion_ml,"
            + "concentracion,precio,precio_oferta,stock,destacado,nuevo,piramide_olfativa";

    private final PerfumeRepository perfumeRepository = mock(PerfumeRepository.class);
    private final FamiliaOlfativaRepository familiaOlfativaRepository =
            mock(FamiliaOlfativaRepository.class);
    private final ImportService service = new ImportService(
            perfumeRepository, familiaOlfativaRepository, new ImportFileParser());

    @BeforeEach
    void setUp() {
        when(familiaOlfativaRepository.findAll()).thenReturn(List.of(
                familia("Cítrica"), familia("Floral"), familia("Amaderada"),
                familia("Oriental/Ambarada")));
        // Por defecto el archivo no coincide con ningún perfume existente.
        when(perfumeRepository.findSameProduct(any(), any(), any())).thenReturn(List.of());
    }

    private static FamiliaOlfativa familia(String nombre) {
        return new FamiliaOlfativa(nombre);
    }

    private static Perfume perfume(Long id, String nombre, String marca, int ml) {
        Perfume perfume = new Perfume(nombre, marca, false, "Fragancia de prueba",
                familia("Cítrica"), Genero.UNISEX, ml, Concentracion.EDT,
                new BigDecimal("10000.00"), null, 3, false, false, "Notas de prueba");
        perfume.setId(id);
        return perfume;
    }

    private static MockMultipartFile csv(String... dataRows) {
        String content = HEADER + "\n" + String.join("\n", dataRows) + "\n";
        return new MockMultipartFile("file", "perfumes.csv", "text/csv",
                content.getBytes(StandardCharsets.UTF_8));
    }

    private static MockMultipartFile json(String content) {
        return new MockMultipartFile("file", "perfumes.json", "application/json",
                content.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void previewDoesNotWriteToRepository() {
        MockMultipartFile file = csv(
                ",\"Aqua Di Gió\",\"Giorgio Armani\",\"false\",\"Eau de toilette\","
                + "\"Cítrica\",\"HOMBRE\",\"100\",\"EDT\",\"15000\",\"\",\"5\","
                + "\"false\",\"false\",\"Bergamota y neroli\"");

        List<ImportRowResponse> rows = service.preview(file);

        assertEquals(1, rows.size());
        assertEquals(2, rows.get(0).fila());
        assertEquals(ImportRowStatus.CREAR, rows.get(0).estado());
        assertEquals("Aqua Di Gió", rows.get(0).datos().nombre());
        assertEquals("Cítrica", rows.get(0).datos().familia());
        assertEquals(new BigDecimal("15000.00"), rows.get(0).datos().precio());
        verify(perfumeRepository, never()).save(any());
        verify(perfumeRepository, never()).flush();
    }

    @Test
    void commitParsesEsArPricesAndBooleanVariants() {
        MockMultipartFile file = csv(
                ",\"Aqua Di Gió\",\"Giorgio Armani\",\"sí\",\"Eau de toilette cítrica\","
                + "\"Cítrica\",\"HOMBRE\",\"100\",\"EDT\",\"$15.000,00\",\"$12.499,50\","
                + "\"12\",\"1\",\"true\",\"Bergamota, neroli y almizcle\"",
                ",\"Chanel N°5\",\"Chanel\",\"No\",\"Fragancia floral clásica\","
                + "\"Floral\",\"MUJER\",\"50\",\"EDP\",\"$ 8.000,00\",\"\",\"0\","
                + "\"0\",\"false\",\"Ylang-ylang, rosa y sándalo\"");

        ImportCommitResponse response = service.commit(file);

        assertEquals(2, response.creados());
        assertEquals(0, response.actualizados());
        assertTrue(response.errores().isEmpty());

        ArgumentCaptor<Perfume> captor = ArgumentCaptor.forClass(Perfume.class);
        verify(perfumeRepository, times(2)).save(captor.capture());
        List<Perfume> saved = captor.getAllValues();

        assertEquals(0, saved.get(0).getPrecio().compareTo(new BigDecimal("15000.00")));
        assertEquals(0, saved.get(0).getPrecioOferta().compareTo(new BigDecimal("12499.50")));
        assertEquals(12, saved.get(0).getStock());
        assertEquals(100, saved.get(0).getPresentacionMl());
        assertEquals(Concentracion.EDT, saved.get(0).getConcentracion());
        assertEquals("Bergamota, neroli y almizcle", saved.get(0).getPiramideOlfativa());
        assertTrue(saved.get(0).isReplica());
        assertTrue(saved.get(0).isDestacado());
        assertTrue(saved.get(0).isNuevo());

        assertEquals(0, saved.get(1).getPrecio().compareTo(new BigDecimal("8000.00")));
        assertNull(saved.get(1).getPrecioOferta());
        assertEquals(0, saved.get(1).getStock());
        assertEquals(50, saved.get(1).getPresentacionMl());
        assertEquals(Genero.MUJER, saved.get(1).getGenero());
        assertFalse(saved.get(1).isReplica());
        assertFalse(saved.get(1).isDestacado());
        assertFalse(saved.get(1).isNuevo());
    }

    @Test
    void commitRejectsUnknownFamiliaAndListsValidOnes() {
        MockMultipartFile file = csv(
                ",\"Aqua Di Gió\",\"Giorgio Armani\",\"false\",\"Eau de toilette\","
                + "\"Inexistente\",\"HOMBRE\",\"100\",\"EDT\",\"15000\",\"\",\"5\","
                + "\"false\",\"false\",\"Bergamota y neroli\"");

        ImportCommitResponse response = service.commit(file);

        assertEquals(0, response.creados());
        assertEquals(1, response.errores().size());
        assertEquals(2, response.errores().get(0).fila());
        String mensaje = response.errores().get(0).mensaje();
        assertTrue(mensaje.contains("La familia olfativa 'Inexistente' no existe"));
        assertTrue(mensaje.contains("Familias válidas:"));
        assertTrue(mensaje.contains("Amaderada"));
        assertTrue(mensaje.contains("Cítrica"));
        assertTrue(mensaje.contains("Floral"));
        assertTrue(mensaje.contains("Oriental/Ambarada"));
        verify(perfumeRepository, never()).save(any());
    }

    @Test
    void commitRejectsRowWithUnknownId() {
        MockMultipartFile file = csv(
                "777,\"Aqua Di Gió\",\"Giorgio Armani\",\"false\",\"Eau de toilette\","
                + "\"Cítrica\",\"HOMBRE\",\"100\",\"EDT\",\"15000\",\"\",\"5\","
                + "\"false\",\"false\",\"Bergamota y neroli\"");
        when(perfumeRepository.findById(777L)).thenReturn(Optional.empty());

        ImportCommitResponse response = service.commit(file);

        assertEquals(0, response.creados());
        assertEquals(1, response.errores().size());
        assertEquals(2, response.errores().get(0).fila());
        assertTrue(response.errores().get(0).mensaje().contains("No existe un perfume con id 777"));
        verify(perfumeRepository, never()).save(any());
    }

    @Test
    void commitRejectsAmbiguousNaturalKeyMatch() {
        MockMultipartFile file = csv(
                ",\"Aqua Di Gió\",\"Giorgio Armani\",\"false\",\"Eau de toilette\","
                + "\"Cítrica\",\"HOMBRE\",\"100\",\"EDT\",\"15000\",\"\",\"5\","
                + "\"false\",\"false\",\"Bergamota y neroli\"");
        when(perfumeRepository.findSameProduct("Aqua Di Gió", "Giorgio Armani", 100))
                .thenReturn(List.of(perfume(1L, "Aqua Di Gió", "Giorgio Armani", 100),
                        perfume(2L, "Aqua Di Gió", "Giorgio Armani", 100)));

        ImportCommitResponse response = service.commit(file);

        assertEquals(0, response.creados());
        assertEquals(1, response.errores().size());
        assertEquals(2, response.errores().get(0).fila());
        assertTrue(response.errores().get(0).mensaje().contains("ambiguo"));
        verify(perfumeRepository, never()).save(any());
    }

    @Test
    void previewMarksRepeatedProductInSameFileAsCreateThenUpdate() {
        MockMultipartFile file = csv(
                ",\"Aqua Di Gió\",\"Giorgio Armani\",\"false\",\"Primera fila\","
                + "\"Cítrica\",\"HOMBRE\",\"100\",\"EDT\",\"15000\",\"\",\"8\","
                + "\"false\",\"false\",\"Bergamota y neroli\"",
                ",\"Aqua Di Gió\",\"Giorgio Armani\",\"false\",\"Segunda fila\","
                + "\"Cítrica\",\"HOMBRE\",\"100\",\"EDT\",\"12500\",\"\",\"20\","
                + "\"false\",\"false\",\"Bergamota y neroli\"");

        List<ImportRowResponse> rows = service.preview(file);

        assertEquals(2, rows.size());
        assertEquals(ImportRowStatus.CREAR, rows.get(0).estado());
        assertEquals(ImportRowStatus.ACTUALIZAR, rows.get(1).estado());
        assertTrue(rows.get(1).mensaje().contains("fila 2"));
        verify(perfumeRepository, never()).save(any());
    }

    @Test
    void commitCreatesThenUpdatesRepeatedProductInSameFile() {
        MockMultipartFile file = csv(
                ",\"Aqua Di Gió\",\"Giorgio Armani\",\"false\",\"Primera fila\","
                + "\"Cítrica\",\"HOMBRE\",\"100\",\"EDT\",\"15000\",\"\",\"8\","
                + "\"false\",\"false\",\"Bergamota y neroli\"",
                ",\"Aqua Di Gió\",\"Giorgio Armani\",\"false\",\"Segunda fila\","
                + "\"Cítrica\",\"HOMBRE\",\"100\",\"EDT\",\"12500\",\"\",\"20\","
                + "\"false\",\"false\",\"Bergamota y neroli\"");

        // Simula la visibilidad inmediata de lo ya guardado (flush del servicio).
        List<Perfume> persisted = new ArrayList<>();
        when(perfumeRepository.findSameProduct(any(), any(), any())).thenAnswer(invocation -> {
            String nombre = invocation.getArgument(0);
            String marca = invocation.getArgument(1);
            Integer ml = invocation.getArgument(2);
            return persisted.stream()
                    .filter(p -> p.getNombre().equalsIgnoreCase(nombre))
                    .filter(p -> p.getMarca().equalsIgnoreCase(marca))
                    .filter(p -> p.getPresentacionMl().equals(ml))
                    .toList();
        });
        when(perfumeRepository.save(any(Perfume.class))).thenAnswer(invocation -> {
            Perfume perfume = invocation.getArgument(0);
            if (!persisted.contains(perfume)) {
                persisted.add(perfume);
            }
            return perfume;
        });

        ImportCommitResponse response = service.commit(file);

        assertEquals(1, response.creados());
        assertEquals(1, response.actualizados());
        assertTrue(response.errores().isEmpty());
        verify(perfumeRepository, times(2)).save(any(Perfume.class));
        assertEquals(1, persisted.size());
        assertEquals(0, persisted.get(0).getPrecio().compareTo(new BigDecimal("12500.00")));
        assertEquals(20, persisted.get(0).getStock());
        assertEquals("Segunda fila", persisted.get(0).getDescripcion());
    }

    @Test
    void commitRejectsOfferNotLowerThanPriceAndNegativeStock() {
        MockMultipartFile file = csv(
                ",\"Aqua Di Gió\",\"Giorgio Armani\",\"false\",\"Eau de toilette\","
                + "\"Cítrica\",\"HOMBRE\",\"100\",\"EDT\",\"15000\",\"15000\",\"5\","
                + "\"false\",\"false\",\"Bergamota y neroli\"",
                ",\"Chanel N°5\",\"Chanel\",\"false\",\"Fragancia floral\","
                + "\"Floral\",\"MUJER\",\"50\",\"EDP\",\"8000\",\"\",\"-2\","
                + "\"false\",\"false\",\"Ylang-ylang y rosa\"");

        List<ImportRowResponse> preview = service.preview(file);
        assertEquals(ImportRowStatus.ERROR, preview.get(0).estado());
        assertEquals(ImportRowStatus.ERROR, preview.get(1).estado());
        assertTrue(preview.get(0).mensaje().contains("El precio de oferta debe ser menor al precio"));
        assertTrue(preview.get(1).mensaje().contains("El stock no puede ser negativo"));

        ImportCommitResponse response = service.commit(file);
        assertEquals(0, response.creados());
        assertEquals(0, response.actualizados());
        assertEquals(2, response.errores().size());
        assertEquals(2, response.errores().get(0).fila());
        assertEquals(3, response.errores().get(1).fila());
        verify(perfumeRepository, never()).save(any());
    }

    @Test
    void commitRejectsOfferGreaterThanPrice() {
        MockMultipartFile file = csv(
                ",\"Aqua Di Gió\",\"Giorgio Armani\",\"false\",\"Eau de toilette\","
                + "\"Cítrica\",\"HOMBRE\",\"100\",\"EDT\",\"15000\",\"16000\",\"5\","
                + "\"false\",\"false\",\"Bergamota y neroli\"");

        ImportCommitResponse response = service.commit(file);

        assertEquals(0, response.creados());
        assertEquals(1, response.errores().size());
        assertEquals(2, response.errores().get(0).fila());
        assertTrue(response.errores().get(0).mensaje()
                .contains("El precio de oferta debe ser menor al precio"));
        verify(perfumeRepository, never()).save(any());
    }

    @Test
    void commitImportsOnlyValidRowsAndReportsErrorsWithRowNumbers() {
        MockMultipartFile file = csv(
                ",\"Aqua Di Gió\",\"Giorgio Armani\",\"false\",\"Eau de toilette\","
                + "\"Cítrica\",\"HOMBRE\",\"100\",\"EDT\",\"15000\",\"\",\"5\","
                + "\"false\",\"false\",\"Bergamota y neroli\"",
                ",\"Chanel N°5\",\"Chanel\",\"false\",\"Fragancia floral\","
                + "\"Floral\",\"MUJER\",\"50\",\"EDP\",\"8000\",\"\",\"-1\","
                + "\"false\",\"false\",\"Ylang-ylang y rosa\"",
                "10,\"Bleu de Chanel\",\"Chanel\",\"false\",\"Fragancia amaderada\","
                + "\"Amaderada\",\"HOMBRE\",\"100\",\"EDT\",\"12000\",\"\",\"7\","
                + "\"true\",\"false\",\"Cedro y sándalo\"",
                ",\"Aqua di Parma\",\"Aqua di Parma\",\"false\",\"Colonia cítrica\","
                + "\"Cítrica\",\"UNISEX\",\"50\",\"EDT\",\"9000\",\"9000\",\"4\","
                + "\"false\",\"true\",\"Bergamota y lavanda\"");
        when(perfumeRepository.findById(10L))
                .thenReturn(Optional.of(perfume(10L, "Bleu de Chanel", "Chanel", 100)));

        ImportCommitResponse response = service.commit(file);

        assertEquals(1, response.creados());
        assertEquals(1, response.actualizados());
        assertEquals(2, response.errores().size());
        assertEquals(3, response.errores().get(0).fila());
        assertTrue(response.errores().get(0).mensaje().contains("El stock no puede ser negativo"));
        assertEquals(5, response.errores().get(1).fila());
        assertTrue(response.errores().get(1).mensaje()
                .contains("El precio de oferta debe ser menor al precio"));
        verify(perfumeRepository, times(2)).save(any(Perfume.class));
    }

    @Test
    void commitImportsJsonWithEsArPriceAndBooleans() {
        MockMultipartFile file = json("[{\"nombre\":\"Aqua Di Gió\","
                + "\"marca\":\"Giorgio Armani\",\"replica\":true,"
                + "\"descripcion\":\"Eau de toilette cítrica\",\"familia\":\"Cítrica\","
                + "\"genero\":\"HOMBRE\",\"presentacion_ml\":100,\"concentracion\":\"EDT\","
                + "\"precio\":15000.50,\"precio_oferta\":12499.50,\"stock\":6,"
                + "\"destacado\":true,\"nuevo\":false,"
                + "\"piramide_olfativa\":\"Bergamota, neroli y almizcle\"}]");

        ImportCommitResponse response = service.commit(file);

        assertEquals(1, response.creados());
        assertEquals(0, response.actualizados());
        assertTrue(response.errores().isEmpty());

        ArgumentCaptor<Perfume> captor = ArgumentCaptor.forClass(Perfume.class);
        verify(perfumeRepository).save(captor.capture());
        Perfume saved = captor.getValue();
        assertEquals(0, saved.getPrecio().compareTo(new BigDecimal("15000.50")));
        assertEquals(0, saved.getPrecioOferta().compareTo(new BigDecimal("12499.50")));
        assertEquals(6, saved.getStock());
        assertEquals(100, saved.getPresentacionMl());
        assertTrue(saved.isReplica());
        assertTrue(saved.isDestacado());
        assertFalse(saved.isNuevo());
    }

    @Test
    void commitRejectsIdUpsertWhenAnotherPerfumeSharesNaturalKey() {
        MockMultipartFile file = csv(
                "10,\"Aqua Di Gió\",\"Giorgio Armani\",\"false\",\"Eau de toilette\","
                + "\"Cítrica\",\"HOMBRE\",\"100\",\"EDT\",\"15000\",\"\",\"5\","
                + "\"false\",\"false\",\"Bergamota y neroli\"");
        when(perfumeRepository.findById(10L))
                .thenReturn(Optional.of(perfume(10L, "Aqua Di Gió", "Giorgio Armani", 100)));
        when(perfumeRepository.findSameProduct("Aqua Di Gió", "Giorgio Armani", 100))
                .thenReturn(List.of(perfume(20L, "Aqua Di Gió", "Giorgio Armani", 100)));

        ImportCommitResponse response = service.commit(file);

        assertEquals(0, response.creados());
        assertEquals(0, response.actualizados());
        assertEquals(1, response.errores().size());
        assertEquals(2, response.errores().get(0).fila());
        assertEquals("Ya existe un perfume con ese nombre, marca y presentación",
                response.errores().get(0).mensaje());
        verify(perfumeRepository, never()).save(any());
    }

    @Test
    void commitIgnoresImagenesAndUnknownColumnsInJson() {
        MockMultipartFile file = json("[{\"nombre\":\"Aqua Di Gió\","
                + "\"marca\":\"Giorgio Armani\",\"familia\":\"Cítrica\","
                + "\"genero\":\"HOMBRE\",\"presentacion_ml\":100,\"precio\":15000,"
                + "\"stock\":5,"
                + "\"imagenes\":[{\"url\":\"https://img/1.jpg\",\"principal\":true}],"
                + "\"color\":\"azul\","
                + "\"notas_extra\":{\"salida\":\"bergamota\"}}]");

        ImportCommitResponse response = service.commit(file);

        assertEquals(1, response.creados());
        assertEquals(0, response.actualizados());
        assertTrue(response.errores().isEmpty());

        ArgumentCaptor<Perfume> captor = ArgumentCaptor.forClass(Perfume.class);
        verify(perfumeRepository).save(captor.capture());
        Perfume saved = captor.getValue();
        assertEquals("Aqua Di Gió", saved.getNombre());
        assertEquals("Giorgio Armani", saved.getMarca());
        assertEquals(100, saved.getPresentacionMl());
        assertEquals(0, saved.getPrecio().compareTo(new BigDecimal("15000.00")));
        assertEquals(5, saved.getStock());
    }
}
