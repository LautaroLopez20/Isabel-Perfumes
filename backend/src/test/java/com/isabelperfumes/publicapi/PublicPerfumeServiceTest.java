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
import com.isabelperfumes.catalog.Imagen;
import com.isabelperfumes.catalog.ImagenRepository;
import com.isabelperfumes.publicapi.dto.PublicPerfumeResponse;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests de {@link PublicPerfumeService}, que hoy solo resuelve el detalle
 * por id. El listado y los destacados ahora los sirve
 * {@link PublicPerfumeQueryService} y se prueban en
 * {@code PublicPerfumeQueryServiceTest}.
 */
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

    @Test
    void getByIdMissingThrowsNotFound() {
        when(perfumeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.getById(99L));
    }

    @Test
    void getByIdReturnsPublicDetailWithFamiliaAndImages() {
        // Réplica en oferta: sin setters escalares, se arma con el constructor
        // de creación (mismos valores que el catálogo, más réplica y precio_oferta).
        Perfume perfume = new Perfume("Alfa", "Marca", true, "Descripción", familia(),
                Genero.UNISEX, 100, Concentracion.EDT, new BigDecimal("15000"),
                new BigDecimal("12000"), 4, true, false, null);
        perfume.setId(10L);
        ReflectionTestUtils.setField(perfume, "createdAt", CREACION);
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

        // Carga por lote: una sola consulta de imágenes con el id pedido.
        verify(familiaOlfativaRepository).findAllById(List.of(1L));
        verify(imagenRepository).findByPerfumeIds(List.of(10L));
    }
}
