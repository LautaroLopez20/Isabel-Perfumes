package com.isabelperfumes.publicapi;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.isabelperfumes.catalog.Concentracion;
import com.isabelperfumes.catalog.FamiliaOlfativa;
import com.isabelperfumes.catalog.FamiliaOlfativaRepository;
import com.isabelperfumes.catalog.Genero;
import com.isabelperfumes.catalog.Imagen;
import com.isabelperfumes.catalog.ImagenRepository;
import com.isabelperfumes.catalog.Perfume;
import com.isabelperfumes.catalog.PerfumeRepository;
import com.isabelperfumes.common.NotFoundException;
import com.isabelperfumes.common.PageResponse;
import com.isabelperfumes.publicapi.dto.PublicPerfumeResponse;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests del read model público: {@link PublicPerfumeQueryService}.
 *
 * <p>El orden del catálogo (disponibles primero; destacados → nuevos →
 * recientes) lo aplica el repositorio en SQL; el servicio solo debe
 * preservar ese orden y paginar con el {@link Pageable} que le pide el
 * controlador. El orden real de SQL se verifica contra PostgreSQL en
 * {@code PerfumeRepositoryQueryTest}.
 */
class PublicPerfumeQueryServiceTest {

    private static final LocalDateTime CREACION = LocalDateTime.of(2026, 6, 1, 12, 0);

    private final PerfumeRepository perfumeRepository = mock(PerfumeRepository.class);
    private final FamiliaOlfativaRepository familiaOlfativaRepository =
            mock(FamiliaOlfativaRepository.class);
    private final ImagenRepository imagenRepository = mock(ImagenRepository.class);

    private final PublicPerfumeQueryService service =
            new PublicPerfumeQueryService(perfumeRepository, familiaOlfativaRepository, imagenRepository);

    private FamiliaOlfativa familia() {
        FamiliaOlfativa familia = new FamiliaOlfativa("Fresca");
        familia.setId(1L);
        return familia;
    }

    private Perfume perfume(Long id, String nombre, int stock, boolean destacado, boolean nuevo,
                            LocalDateTime createdAt) {
        Perfume perfume = new Perfume(nombre, "Marca", false, "Descripción", familia(),
                Genero.UNISEX, 100, Concentracion.EDT, new BigDecimal("15000"), null, stock,
                destacado, nuevo, null);
        perfume.setId(id);
        // El agregado no expone setter de createdAt (@CreationTimestamp): se inyecta
        // por reflexión solo para el test.
        ReflectionTestUtils.setField(perfume, "createdAt", createdAt);
        return perfume;
    }

    /**
     * Stub del repositorio paginado: pagina y corta como lo haría SQL, para que
     * el servicio solo reciba la página que pidió.
     */
    private void stubFindPublicWithOrder(List<Perfume> matches) {
        when(perfumeRepository.findPublicWithOrder(
                any(), any(), any(), any(), anyBoolean(), anyBoolean(), anyBoolean(),
                any(Pageable.class)))
                .thenAnswer(invocation -> {
                    Pageable pageable = invocation.getArgument(7);
                    int from = Math.min(pageable.getPageNumber() * pageable.getPageSize(),
                            matches.size());
                    int to = Math.min(from + pageable.getPageSize(), matches.size());
                    return new PageImpl<>(matches.subList(from, to), pageable, matches.size());
                });
    }

    private List<Long> ids(PageResponse<PublicPerfumeResponse> result) {
        return result.content().stream().map(PublicPerfumeResponse::id).toList();
    }

    // ---- list(): orden delegado en SQL ----

    @Test
    void listKeepsSqlOrderAvailableBeforeSoldOut() {
        // El repositorio devuelve las filas ya ordenadas por SQL: disponibles
        // primero, agotados (aunque sean destacados) al final.
        Perfume disponibleComun = perfume(1L, "Alfa", 5, false, false, CREACION);
        Perfume agotadoDestacado = perfume(3L, "Zeta", 0, true, false, CREACION);
        stubFindPublicWithOrder(List.of(disponibleComun, agotadoDestacado));

        PageResponse<PublicPerfumeResponse> result =
                service.list(null, null, null, null, null, null, null, 0, 24);

        assertEquals(List.of(1L, 3L), ids(result));
        assertEquals(2L, result.totalElements());
    }

    @Test
    void listKeepsSqlOrderDestacadoThenNuevoThenRecent() {
        // Orden SQL dentro del grupo de disponibles: destacado → nuevo →
        // recientes (createdAt DESC) → restantes.
        Perfume destacado = perfume(2L, "B", 5, true, false, CREACION.minusDays(30));
        Perfume nuevo = perfume(3L, "C", 5, false, true, CREACION.minusDays(10));
        Perfume reciente = perfume(4L, "D", 5, false, false, CREACION.plusDays(3));
        Perfume antiguo = perfume(1L, "A", 5, false, false, CREACION);
        stubFindPublicWithOrder(List.of(destacado, nuevo, reciente, antiguo));

        PageResponse<PublicPerfumeResponse> result =
                service.list(null, null, null, null, null, null, null, 0, 24);

        assertEquals(List.of(2L, 3L, 4L, 1L), ids(result));
    }

    // ---- list(): filtros ----

    @Test
    void listWithoutDisponibleKeepsSoldOutAndDisablesStockFilter() {
        Perfume disponible = perfume(1L, "Alfa", 5, false, false, CREACION);
        Perfume agotado = perfume(2L, "Beta", 0, false, false, CREACION);
        stubFindPublicWithOrder(List.of(disponible, agotado));

        PageResponse<PublicPerfumeResponse> result =
                service.list(null, null, null, null, null, null, null, 0, 24);

        // Sin el filtro, los agotados también se muestran (invariante 7).
        assertEquals(List.of(1L, 2L), ids(result));

        ArgumentCaptor<Boolean> disponibleCaptor = ArgumentCaptor.forClass(Boolean.class);
        verify(perfumeRepository).findPublicWithOrder(any(), any(), any(), any(),
                disponibleCaptor.capture(), anyBoolean(), anyBoolean(), any());
        assertFalse(disponibleCaptor.getValue());
    }

    @Test
    void listWithDisponibleTrueEnablesStockFilter() {
        stubFindPublicWithOrder(List.of());

        service.list(null, null, null, null, true, null, null, 0, 24);

        ArgumentCaptor<Boolean> disponibleCaptor = ArgumentCaptor.forClass(Boolean.class);
        verify(perfumeRepository).findPublicWithOrder(any(), any(), any(), any(),
                disponibleCaptor.capture(), anyBoolean(), anyBoolean(), any());
        assertTrue(disponibleCaptor.getValue());
    }

    @Test
    void listWithOfertaEnablesOfferFilter() {
        stubFindPublicWithOrder(List.of());

        service.list(null, null, null, null, null, true, null, 0, 24);

        ArgumentCaptor<Boolean> ofertaCaptor = ArgumentCaptor.forClass(Boolean.class);
        verify(perfumeRepository).findPublicWithOrder(any(), any(), any(), any(),
                anyBoolean(), ofertaCaptor.capture(), anyBoolean(), any());
        assertTrue(ofertaCaptor.getValue());
    }

    @Test
    void listSearchTrimsAndLowercasesPatternAndMarcaFilter() {
        stubFindPublicWithOrder(List.of());

        service.list("  Agua ", null, null, "Chanel", null, null, null, 0, 24);

        ArgumentCaptor<String> searchCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> marcaCaptor = ArgumentCaptor.forClass(String.class);
        verify(perfumeRepository).findPublicWithOrder(searchCaptor.capture(), any(), any(),
                marcaCaptor.capture(), anyBoolean(), anyBoolean(), anyBoolean(), any());
        assertEquals("%agua%", searchCaptor.getValue());
        assertEquals("chanel", marcaCaptor.getValue());
    }

    // ---- list(): paginación y clamp de size ----

    @Test
    void listClampsPageAndSize() {
        stubFindPublicWithOrder(List.of());

        PageResponse<PublicPerfumeResponse> result =
                service.list(null, null, null, null, null, null, null, -3, 500);

        assertEquals(0, result.page());
        assertEquals(100, result.size());
        assertEquals(0, result.totalPages());

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(perfumeRepository).findPublicWithOrder(any(), any(), any(), any(),
                anyBoolean(), anyBoolean(), anyBoolean(), pageableCaptor.capture());
        assertEquals(0, pageableCaptor.getValue().getPageNumber());
        assertEquals(100, pageableCaptor.getValue().getPageSize());
    }

    @Test
    void listPaginatesSecondPageAndBeyondEnd() {
        // Filas como las devolvería SQL con el desempate por id DESC.
        List<Perfume> matches = java.util.stream.IntStream.rangeClosed(1, 25)
                .mapToObj(i -> perfume(26L - i, "Perfume " + i, 5, false, false, CREACION))
                .toList();
        stubFindPublicWithOrder(matches);

        PageResponse<PublicPerfumeResponse> secondPage =
                service.list(null, null, null, null, null, null, null, 1, 24);
        PageResponse<PublicPerfumeResponse> beyondEnd =
                service.list(null, null, null, null, null, null, null, 2, 24);

        assertEquals(1, secondPage.page());
        assertEquals(24, secondPage.size());
        assertEquals(25L, secondPage.totalElements());
        assertEquals(2, secondPage.totalPages());
        assertEquals(1, secondPage.content().size());
        // SQL ordena por id DESC: la segunda página queda con el id más bajo.
        assertEquals(1L, (long) secondPage.content().get(0).id());

        assertEquals(2, beyondEnd.page());
        assertTrue(beyondEnd.content().isEmpty());
        assertEquals(25L, beyondEnd.totalElements());
        assertEquals(2, beyondEnd.totalPages());
    }

    @Test
    void listClampsSizeToAtLeastOne() {
        stubFindPublicWithOrder(List.of());

        PageResponse<PublicPerfumeResponse> result =
                service.list(null, null, null, null, null, null, null, 0, 0);

        assertEquals(0, result.page());
        assertEquals(1, result.size());

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(perfumeRepository).findPublicWithOrder(any(), any(), any(), any(),
                anyBoolean(), anyBoolean(), anyBoolean(), pageableCaptor.capture());
        assertEquals(1, pageableCaptor.getValue().getPageSize());
    }

    // ---- list(): mapeo a DTO ----

    @Test
    void listMapsDisponibleFlagWithoutExposingStock() {
        Perfume conStock = perfume(1L, "Alfa", 7, false, false, CREACION);
        Perfume sinStock = perfume(2L, "Beta", 0, false, false, CREACION);
        stubFindPublicWithOrder(List.of(conStock, sinStock));

        PageResponse<PublicPerfumeResponse> result =
                service.list(null, null, null, null, null, null, null, 0, 24);

        assertTrue(result.content().stream()
                .anyMatch(perfume -> perfume.id() == 1L && perfume.disponible()));
        assertTrue(result.content().stream()
                .anyMatch(perfume -> perfume.id() == 2L && !perfume.disponible()));
    }

    @Test
    void listBatchLoadsFamiliasAndImagesForThePageIds() {
        FamiliaOlfativa frescaCargada = new FamiliaOlfativa("Fresca Importada");
        frescaCargada.setId(1L);
        FamiliaOlfativa amaderada = new FamiliaOlfativa("Amaderada");
        amaderada.setId(2L);

        Perfume alfa = new Perfume("Alfa", "Marca", false, "Descripción", familia(),
                Genero.UNISEX, 100, Concentracion.EDT, new BigDecimal("15000"), null, 5,
                false, false, null);
        alfa.setId(10L);
        FamiliaOlfativa otraFamilia = new FamiliaOlfativa("Otra");
        otraFamilia.setId(2L);
        Perfume beta = new Perfume("Beta", "Marca", false, "Descripción", otraFamilia,
                Genero.MUJER, 50, Concentracion.EDP, new BigDecimal("19000"), null, 3,
                false, false, null);
        beta.setId(20L);

        Imagen imagenAlfa = new Imagen(alfa, "https://img/10.jpg", "p10", 0, true);
        Imagen imagenBeta = new Imagen(beta, "https://img/20.jpg", "p20", 0, true);

        stubFindPublicWithOrder(List.of(alfa, beta));
        when(familiaOlfativaRepository.findAllById(List.of(1L, 2L)))
                .thenReturn(List.of(frescaCargada, amaderada));
        when(imagenRepository.findByPerfumeIds(List.of(10L, 20L)))
                .thenReturn(List.of(imagenAlfa, imagenBeta));

        PageResponse<PublicPerfumeResponse> result =
                service.list(null, null, null, null, null, null, null, 0, 24);

        // Una sola carga por lote con los ids de la página (sin N+1).
        verify(familiaOlfativaRepository).findAllById(List.of(1L, 2L));
        verify(imagenRepository).findByPerfumeIds(List.of(10L, 20L));

        // El nombre de familia viene de la carga por lote, no de la entidad.
        assertEquals("Fresca Importada", result.content().get(0).familia().nombre());
        assertEquals("Amaderada", result.content().get(1).familia().nombre());
        assertEquals(List.of("https://img/10.jpg"), result.content().get(0).imagenes().stream()
                .map(PublicPerfumeResponse.ImagenRef::url).toList());
        assertEquals(List.of("https://img/20.jpg"), result.content().get(1).imagenes().stream()
                .map(PublicPerfumeResponse.ImagenRef::url).toList());
    }

    // ---- destacados() ----

    @Test
    void destacadosClampsLimit() {
        List<Perfume> destacados = java.util.stream.IntStream.rangeClosed(1, 12)
                .mapToObj(i -> perfume((long) i, "Destacado " + i, 3, true, false,
                        CREACION.minusDays(i)))
                .toList();
        when(perfumeRepository.findByDestacadoTrueAndStockGreaterThan(0))
                .thenReturn(destacados);

        assertEquals(1, service.destacados(0).size());
        assertEquals(8, service.destacados(20).size());
    }

    @Test
    void destacadosAreLimitedToEightWithStock() {
        List<Perfume> destacados = java.util.stream.IntStream.rangeClosed(1, 12)
                .mapToObj(i -> perfume((long) i, "Destacado " + i, 3, true, false,
                        CREACION.minusDays(i)))
                .toList();
        when(perfumeRepository.findByDestacadoTrueAndStockGreaterThan(0))
                .thenReturn(destacados);

        List<PublicPerfumeResponse> result = service.destacados(20);

        assertEquals(8, result.size());
        assertEquals(1L, (long) result.get(0).id());
        verify(perfumeRepository).findByDestacadoTrueAndStockGreaterThan(0);
    }

    @Test
    void destacadosKeepSqlOrderCreatedAtDescThenIdDesc() {
        // El repositorio devuelve los destacados con stock ya ordenados por
        // createdAt DESC, id DESC; el servicio no debe reordenarlos.
        Perfume p1 = perfume(1L, "P1", 3, true, false, CREACION.plusDays(5));
        Perfume p2 = perfume(2L, "P2", 3, true, false, CREACION.plusDays(2));
        Perfume p3 = perfume(3L, "P3", 3, true, false, CREACION.plusDays(8));
        Perfume p4 = perfume(4L, "P4", 3, true, false, CREACION.plusDays(1));
        when(perfumeRepository.findByDestacadoTrueAndStockGreaterThan(0))
                .thenReturn(List.of(p3, p1, p2, p4));

        List<PublicPerfumeResponse> result = service.destacados(20);

        assertEquals(4, result.size());
        assertEquals(3L, (long) result.get(0).id()); // createdAt más reciente
        assertEquals(1L, (long) result.get(1).id());
        assertEquals(2L, (long) result.get(2).id());
        assertEquals(4L, (long) result.get(3).id()); // createdAt más antiguo
        verify(perfumeRepository).findByDestacadoTrueAndStockGreaterThan(0);
    }

    @Test
    void destacadosBatchLoadsWithTheIdsOfTheReturnedPage() {
        Perfume p1 = perfume(11L, "P1", 3, true, false, CREACION.plusDays(5));
        Perfume p2 = perfume(12L, "P2", 3, true, false, CREACION.plusDays(2));
        when(perfumeRepository.findByDestacadoTrueAndStockGreaterThan(0))
                .thenReturn(List.of(p1, p2));
        Imagen imagen = new Imagen(p1, "https://img/11.jpg", "p11", 0, true);
        when(imagenRepository.findByPerfumeIds(List.of(11L, 12L)))
                .thenReturn(List.of(imagen));

        List<PublicPerfumeResponse> result = service.destacados(8);

        assertEquals(2, result.size());
        verify(imagenRepository).findByPerfumeIds(List.of(11L, 12L));
        assertEquals(1, result.get(0).imagenes().size());
        assertTrue(result.get(1).imagenes().isEmpty());
    }

    // ---- getById() ----

    @Test
    void getByIdMissingThrowsNotFound() {
        when(perfumeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.getById(99L));
    }

    @Test
    void getByIdReturnsPublicDetailWithFamiliaAndImages() {
        Perfume perfume = new Perfume("Alfa", "Marca", true, "Descripción", familia(),
                Genero.UNISEX, 100, Concentracion.EDT, new BigDecimal("15000"),
                new BigDecimal("12000"), 4, true, false, null);
        perfume.setId(10L);
        ReflectionTestUtils.setField(perfume, "createdAt", CREACION);

        FamiliaOlfativa familiaCargada = new FamiliaOlfativa("Fresca Importada");
        familiaCargada.setId(1L);
        Imagen principal = new Imagen(perfume, "https://img/1.jpg", "p1", 1, true);
        Imagen secundaria = new Imagen(perfume, "https://img/2.jpg", "p2", 2, false);

        when(perfumeRepository.findById(10L)).thenReturn(Optional.of(perfume));
        when(familiaOlfativaRepository.findAllById(List.of(1L)))
                .thenReturn(List.of(familiaCargada));
        when(imagenRepository.findByPerfumeIds(List.of(10L)))
                .thenReturn(List.of(principal, secundaria));

        PublicPerfumeResponse result = service.getById(10L);

        assertEquals(10L, (long) result.id());
        assertTrue(result.replica());
        assertTrue(result.disponible());
        assertEquals(new BigDecimal("12000"), result.precioOferta());
        assertEquals(1L, (long) result.familia().id());
        assertEquals("Fresca Importada", result.familia().nombre());
        assertEquals(List.of("https://img/1.jpg", "https://img/2.jpg"),
                result.imagenes().stream().map(PublicPerfumeResponse.ImagenRef::url).toList());
        assertTrue(result.imagenes().get(0).principal());
        assertFalse(result.imagenes().get(1).principal());

        verify(familiaOlfativaRepository).findAllById(List.of(1L));
        verify(imagenRepository).findByPerfumeIds(List.of(10L));
    }

    @Test
    void getByIdLoadsFamiliasAndImagesInOneBatchPerCall() {
        Perfume perfume = perfume(10L, "Alfa", 4, false, false, CREACION);
        when(perfumeRepository.findById(10L)).thenReturn(Optional.of(perfume));

        service.getById(10L);
        service.getById(10L);

        verify(familiaOlfativaRepository, times(2)).findAllById(List.of(1L));
        verify(imagenRepository, times(2)).findByPerfumeIds(List.of(10L));
    }
}
