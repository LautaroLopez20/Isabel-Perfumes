package com.isabelperfumes.publicapi;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.isabelperfumes.catalog.Concentracion;
import com.isabelperfumes.catalog.FamiliaOlfativa;
import com.isabelperfumes.catalog.FamiliaOlfativaRepository;
import com.isabelperfumes.catalog.Genero;
import com.isabelperfumes.catalog.Perfume;
import com.isabelperfumes.catalog.PerfumeRepository;
import com.isabelperfumes.common.NotFoundException;
import com.isabelperfumes.common.PageResponse;
import com.isabelperfumes.imagen.Imagen;
import com.isabelperfumes.imagen.ImagenRepository;
import com.isabelperfumes.publicapi.dto.PublicPerfumeResponse;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PublicPerfumeServiceTest {

    private static final LocalDateTime CREACION = LocalDateTime.of(2026, 6, 1, 12, 0);

    private final PerfumeRepository perfumeRepository = mock(PerfumeRepository.class);
    private final FamiliaOlfativaRepository familiaOlfativaRepository =
            mock(FamiliaOlfativaRepository.class);
    private final ImagenRepository imagenRepository = mock(ImagenRepository.class);

    private final PublicPerfumeService service = new PublicPerfumeService(
            perfumeRepository, familiaOlfativaRepository, imagenRepository);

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
        perfume.setCreatedAt(createdAt);
        return perfume;
    }

    private void stubCount(long total) {
        when(perfumeRepository.countPublic(any(), any(), any(), any(), anyBoolean(),
                anyBoolean(), anyBoolean())).thenReturn(total);
    }

    private void stubSearch(List<Perfume> perfumes) {
        when(perfumeRepository.searchPublic(any(), any(), any(), any(), anyBoolean(),
                anyBoolean(), anyBoolean())).thenReturn(perfumes);
    }

    private List<Long> ids(PageResponse<PublicPerfumeResponse> result) {
        return result.content().stream().map(PublicPerfumeResponse::id).toList();
    }

    @Test
    void listPutsAvailableBeforeSoldOutEvenWhenSoldOutIsFeatured() {
        Perfume agotadoDestacado = perfume(3L, "Zeta", 0, true, false, CREACION);
        Perfume disponibleComun = perfume(1L, "Alfa", 5, false, false, CREACION);
        stubCount(2L);
        stubSearch(List.of(agotadoDestacado, disponibleComun));

        PageResponse<PublicPerfumeResponse> result =
                service.list(null, null, null, null, null, null, null, 0, 24);

        assertEquals(List.of(1L, 3L), ids(result));
        assertEquals(2L, result.totalElements());
    }

    @Test
    void listOrdersDestacadoThenNuevoThenRecentWithinAvailableGroup() {
        Perfume reciente = perfume(4L, "D", 5, false, false, CREACION.plusDays(3));
        Perfume destacado = perfume(2L, "B", 5, true, false, CREACION.minusDays(30));
        Perfume nuevo = perfume(3L, "C", 5, false, true, CREACION.minusDays(10));
        Perfume antiguo = perfume(1L, "A", 5, false, false, CREACION);
        stubCount(4L);
        stubSearch(List.of(reciente, destacado, nuevo, antiguo));

        PageResponse<PublicPerfumeResponse> result =
                service.list(null, null, null, null, null, null, null, 0, 24);

        assertEquals(List.of(2L, 3L, 4L, 1L), ids(result));
    }

    @Test
    void listWithoutDisponibleKeepsSoldOutAndDisablesStockFilter() {
        Perfume disponible = perfume(1L, "Alfa", 5, false, false, CREACION);
        Perfume agotado = perfume(2L, "Beta", 0, false, false, CREACION);
        stubCount(2L);
        stubSearch(List.of(disponible, agotado));

        PageResponse<PublicPerfumeResponse> result =
                service.list(null, null, null, null, null, null, null, 0, 24);

        assertEquals(List.of(1L, 2L), ids(result));
        ArgumentCaptor<Boolean> disponibleCaptor = ArgumentCaptor.forClass(Boolean.class);
        verify(perfumeRepository).searchPublic(any(), any(), any(), any(),
                disponibleCaptor.capture(), anyBoolean(), anyBoolean());
        assertFalse(disponibleCaptor.getValue());
    }

    @Test
    void listWithDisponibleTrueEnablesStockFilter() {
        stubCount(0L);
        stubSearch(List.of());

        service.list(null, null, null, null, true, null, null, 0, 24);

        ArgumentCaptor<Boolean> disponibleCaptor = ArgumentCaptor.forClass(Boolean.class);
        verify(perfumeRepository).searchPublic(any(), any(), any(), any(),
                disponibleCaptor.capture(), anyBoolean(), anyBoolean());
        assertTrue(disponibleCaptor.getValue());
    }

    @Test
    void listWithOfertaEnablesOfferFilter() {
        stubCount(0L);
        stubSearch(List.of());

        service.list(null, null, null, null, null, true, null, 0, 24);

        ArgumentCaptor<Boolean> ofertaCaptor = ArgumentCaptor.forClass(Boolean.class);
        verify(perfumeRepository).searchPublic(any(), any(), any(), any(), anyBoolean(),
                ofertaCaptor.capture(), anyBoolean());
        assertTrue(ofertaCaptor.getValue());
    }

    @Test
    void listSearchTrimsAndLowercasesPatternAndMarcaFilter() {
        stubCount(0L);
        stubSearch(List.of());

        service.list("  Agua ", null, null, "Chanel", null, null, null, 0, 24);

        ArgumentCaptor<String> searchCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> marcaCaptor = ArgumentCaptor.forClass(String.class);
        verify(perfumeRepository).searchPublic(searchCaptor.capture(), any(), any(),
                marcaCaptor.capture(), anyBoolean(), anyBoolean(), anyBoolean());
        assertEquals("%agua%", searchCaptor.getValue());
        assertEquals("chanel", marcaCaptor.getValue());
    }

    @Test
    void listClampsPageAndSize() {
        stubCount(0L);
        stubSearch(List.of());

        PageResponse<PublicPerfumeResponse> result =
                service.list(null, null, null, null, null, null, null, -3, 500);

        assertEquals(0, result.page());
        assertEquals(100, result.size());
        assertEquals(0, result.totalPages());
    }

    @Test
    void listPaginatesSecondPageAndBeyondEnd() {
        List<Perfume> matches = java.util.stream.IntStream.rangeClosed(1, 25)
                .mapToObj(i -> perfume((long) i, "Perfume " + i, 5, false, false, CREACION))
                .toList();
        stubCount(25L);
        stubSearch(matches);

        PageResponse<PublicPerfumeResponse> secondPage =
                service.list(null, null, null, null, null, null, null, 1, 24);
        PageResponse<PublicPerfumeResponse> beyondEnd =
                service.list(null, null, null, null, null, null, null, 2, 24);

        assertEquals(1, secondPage.page());
        assertEquals(24, secondPage.size());
        assertEquals(25L, secondPage.totalElements());
        assertEquals(2, secondPage.totalPages());
        assertEquals(1, secondPage.content().size());
        // A igual createdAt el desempate es por id DESC: la segunda página
        // contiene el id más bajo.
        assertEquals(1L, (long) secondPage.content().get(0).id());

        assertEquals(2, beyondEnd.page());
        assertTrue(beyondEnd.content().isEmpty());
        assertEquals(2, beyondEnd.totalPages());
    }

    @Test
    void listClampsSizeToAtLeastOne() {
        stubCount(0L);
        stubSearch(List.of());

        PageResponse<PublicPerfumeResponse> result =
                service.list(null, null, null, null, null, null, null, 0, 0);

        assertEquals(0, result.page());
        assertEquals(1, result.size());
    }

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
    void listMapsDisponibleFlagWithoutExposingStock() {
        Perfume conStock = perfume(1L, "Alfa", 7, false, false, CREACION);
        Perfume sinStock = perfume(2L, "Beta", 0, false, false, CREACION);
        stubCount(2L);
        stubSearch(List.of(conStock, sinStock));

        PageResponse<PublicPerfumeResponse> result =
                service.list(null, null, null, null, null, null, null, 0, 24);

        assertTrue(result.content().stream()
                .anyMatch(perfume -> perfume.id() == 1L && perfume.disponible()));
        assertTrue(result.content().stream()
                .anyMatch(perfume -> perfume.id() == 2L && !perfume.disponible()));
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
    void destacadosOrderByCreatedAtDescThenIdDesc() {
        // Perfumes with different creation dates, all destacado=true and stock>0
        Perfume p1 = perfume(1L, "P1", 3, true, false, CREACION.plusDays(5));
        Perfume p2 = perfume(2L, "P2", 3, true, false, CREACION.plusDays(2));
        Perfume p3 = perfume(3L, "P3", 3, true, false, CREACION.plusDays(8));
        Perfume p4 = perfume(4L, "P4", 3, true, false, CREACION.plusDays(1));
        when(perfumeRepository.findByDestacadoTrueAndStockGreaterThan(0))
                .thenReturn(List.of(p1, p2, p3, p4));

        List<PublicPerfumeResponse> result = service.destacados(20);

        // Order: createdAt DESC → id DESC: p3(8 days), p1(5 days), p2(2 days), p4(1 day)
        assertEquals(4, result.size());
        assertEquals(3L, (long) result.get(0).id()); // newest createdAt
        assertEquals(1L, (long) result.get(1).id());
        assertEquals(2L, (long) result.get(2).id());
        assertEquals(4L, (long) result.get(3).id()); // oldest createdAt, but highest id among equals
        verify(perfumeRepository).findByDestacadoTrueAndStockGreaterThan(0);
    }

    @Test
    void getByIdMissingThrowsNotFound() {
        when(perfumeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.getById(99L));
    }

    @Test
    void getByIdReturnsPublicDetailWithFamiliaAndImages() {
        Perfume perfume = perfume(10L, "Alfa", 4, true, false, CREACION);
        perfume.setPrecioOferta(new BigDecimal("12000"));
        perfume.setReplica(true);
        when(perfumeRepository.findById(10L)).thenReturn(Optional.of(perfume));
        Imagen principal = new Imagen(perfume, "https://img/1.jpg", "p1", 1, true);
        Imagen secundaria = new Imagen(perfume, "https://img/2.jpg", "p2", 2, false);
        when(imagenRepository.findByPerfumeIds(List.of(10L)))
                .thenReturn(List.of(principal, secundaria));

        PublicPerfumeResponse result = service.getById(10L);

        assertEquals(10L, (long) result.id());
        assertTrue(result.replica());
        assertTrue(result.disponible());
        assertEquals(new BigDecimal("12000"), result.precioOferta());
        assertEquals(1L, (long) result.familia().id());
        assertEquals("Fresca", result.familia().nombre());
        assertEquals(List.of("https://img/1.jpg", "https://img/2.jpg"),
                result.imagenes().stream().map(PublicPerfumeResponse.ImagenRef::url).toList());
        assertTrue(result.imagenes().get(0).principal());
        assertFalse(result.imagenes().get(1).principal());
    }
}
