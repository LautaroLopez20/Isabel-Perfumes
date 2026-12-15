package com.isabelperfumes.catalog;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.isabelperfumes.catalog.dto.PerfumeResponse;
import com.isabelperfumes.common.PageResponse;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminPerfumeQueryServiceTest {

    private final PerfumeRepository perfumeRepository = mock(PerfumeRepository.class);
    private final FamiliaOlfativaRepository familiaOlfativaRepository = mock(FamiliaOlfativaRepository.class);
    private final ImagenRepository imagenRepository = mock(ImagenRepository.class);

    private final AdminPerfumeQueryService service =
            new AdminPerfumeQueryService(perfumeRepository, familiaOlfativaRepository, imagenRepository);

    private FamiliaOlfativa familia() {
        FamiliaOlfativa familia = new FamiliaOlfativa("Fresca");
        familia.setId(1L);
        return familia;
    }

    private Perfume perfume() {
        Perfume perfume = new Perfume("Aqua", "Marca", false, null, familia(), Genero.UNISEX, 100,
                null, new BigDecimal("10000"), null, 5, false, false, null);
        perfume.setId(10L);
        return perfume;
    }

    /**
     * La entidad no expone setter de createdAt (lo pone Hibernate con
     * @CreationTimestamp); el setup lo asigna por reflexión.
     */
    private static void setCreatedAt(Perfume perfume, LocalDateTime createdAt) {
        try {
            var field = Perfume.class.getDeclaredField("createdAt");
            field.setAccessible(true);
            field.set(perfume, createdAt);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void listFiltersBySearchFamiliaGeneroStockAndConFoto() {
        Perfume perfume = perfume();
        when(perfumeRepository.findAllAdminWithFilters(
                any(), any(), any(), anyBoolean(), anyBoolean(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(perfume), PageRequest.of(0, 10), 1));
        when(familiaOlfativaRepository.findAllById(List.of(1L)))
                .thenReturn(List.of(familia()));
        when(imagenRepository.findPerfumeIdsWithImagen(List.of(10L)))
                .thenReturn(List.of(10L));

        PageResponse<PerfumeResponse> page = service.list("Aqua", null, Genero.UNISEX,
                StockFilter.DISPONIBLE, true, 0, 10);

        assertEquals(1, page.content().size());
        assertTrue(page.content().get(0).conFoto());
        assertEquals(10L, page.content().get(0).id());
        assertEquals(1L, page.content().get(0).familiaId());
        assertEquals("Fresca", page.content().get(0).familiaNombre());

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(perfumeRepository).findAllAdminWithFilters(eq("%aqua%"), any(), eq(Genero.UNISEX),
                eq(true), eq(false), eq(true), pageableCaptor.capture());

        Pageable pageable = pageableCaptor.getValue();
        assertEquals(0, pageable.getPageNumber());
        assertEquals(10, pageable.getPageSize());

        assertEquals(Sort.Direction.DESC,
                pageable.getSort().getOrderFor("createdAt").getDirection());
    }

    @Test
    void listClampsPageAndSize() {
        when(perfumeRepository.findAllAdminWithFilters(
                any(), any(), any(), anyBoolean(), anyBoolean(), any(), any()))
                .thenReturn(new PageImpl<Perfume>(List.of()));

        service.list(null, null, null, null, null, -5, 500);
        service.list(null, null, null, null, null, 0, 0);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(perfumeRepository, times(2))
                .findAllAdminWithFilters(any(), any(), any(), anyBoolean(), anyBoolean(), any(),
                        pageableCaptor.capture());
        List<Pageable> pageables = pageableCaptor.getAllValues();

        assertEquals(0, pageables.get(0).getPageNumber());
        assertEquals(100, pageables.get(0).getPageSize());
        assertEquals(0, pageables.get(1).getPageNumber());
        assertEquals(1, pageables.get(1).getPageSize());
    }

    @Test
    void listWithConFotoFalse() {
        Perfume perfume = perfume();
        when(perfumeRepository.findAllAdminWithFilters(
                any(), any(), any(), anyBoolean(), anyBoolean(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(perfume), PageRequest.of(0, 10), 1));

        PageResponse<PerfumeResponse> page = service.list(null, null, null, null, false, 0, 10);

        assertEquals(1, page.content().size());
        assertFalse(page.content().get(0).conFoto());
    }

    @Test
    void listWithConFotoTrue() {
        Perfume perfume = perfume();
        when(perfumeRepository.findAllAdminWithFilters(
                any(), any(), any(), anyBoolean(), anyBoolean(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(perfume), PageRequest.of(0, 10), 1));
        when(imagenRepository.findPerfumeIdsWithImagen(List.of(10L)))
                .thenReturn(List.of(10L));

        PageResponse<PerfumeResponse> page = service.list(null, null, null, null, true, 0, 10);

        assertEquals(1, page.content().size());
        assertTrue(page.content().get(0).conFoto());
    }

    @Test
    void listOrderByCreatedAtDesc() {
        Perfume p1 = new Perfume("Perfume1", "Marca1", false, null, familia(), Genero.UNISEX, 100,
                null, new BigDecimal("10000"), null, 5, false, false, null);
        p1.setId(1L);
        setCreatedAt(p1, LocalDateTime.parse("2024-01-01T10:00:00"));

        Perfume p2 = new Perfume("Perfume2", "Marca2", false, null, familia(), Genero.UNISEX, 100,
                null, new BigDecimal("10000"), null, 5, false, false, null);
        p2.setId(2L);
        setCreatedAt(p2, LocalDateTime.parse("2024-02-01T10:00:00"));

        when(perfumeRepository.findAllAdminWithFilters(
                any(), any(), any(), anyBoolean(), anyBoolean(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(p2, p1), PageRequest.of(0, 10), 2));

        PageResponse<PerfumeResponse> page = service.list(null, null, null, null, null, 0, 10);

        assertEquals(2, page.content().size());
        assertEquals("Perfume2", page.content().get(0).nombre());
        assertEquals("Perfume1", page.content().get(1).nombre());
    }
}
