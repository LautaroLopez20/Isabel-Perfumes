package com.isabelperfumes.catalog;

import java.math.BigDecimal;
import java.util.Optional;

import com.isabelperfumes.catalog.dto.EtiquetaUpdateRequest;
import com.isabelperfumes.catalog.dto.PerfumeCreateRequest;
import com.isabelperfumes.catalog.dto.PerfumeResponse;
import com.isabelperfumes.catalog.dto.PerfumeUpdateRequest;
import com.isabelperfumes.common.BadRequestException;
import com.isabelperfumes.common.ConflictException;
import com.isabelperfumes.common.NotFoundException;
import com.isabelperfumes.imagen.ImagenRepository;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PerfumeServiceTest {

    private final PerfumeRepository perfumeRepository = mock(PerfumeRepository.class);
    private final FamiliaOlfativaRepository familiaOlfativaRepository = mock(FamiliaOlfativaRepository.class);
    private final ImagenRepository imagenRepository = mock(ImagenRepository.class);

    private final PerfumeService service =
            new PerfumeService(perfumeRepository, familiaOlfativaRepository, imagenRepository);

    private FamiliaOlfativa familia() {
        FamiliaOlfativa familia = new FamiliaOlfativa("Fresca");
        familia.setId(1L);
        return familia;
    }

    private Perfume perfume() {
        Perfume perfume = new Perfume("Aqua", "Marca", false, null, familia(), Genero.UNISEX, 100,
                Concentracion.EDT, new BigDecimal("10000"), null, 5, false, false, null);
        perfume.setId(10L);
        return perfume;
    }

    private PerfumeCreateRequest createRequest(BigDecimal precio, BigDecimal precioOferta,
                                               Integer stock) {
        return new PerfumeCreateRequest("Aqua", "Marca", false, null, 1L, Genero.UNISEX, 100,
                Concentracion.EDT, precio, precioOferta, stock, false, false, null);
    }

    private PerfumeUpdateRequest updateRequest() {
        return new PerfumeUpdateRequest("Aqua", "Marca", false, null, 1L, Genero.UNISEX, 100,
                Concentracion.EDT, new BigDecimal("10000"), null, 5, false, false, null);
    }

    @Test
    void createWithOfferPriceNotLowerThanPriceThrows() {
        assertThrows(BadRequestException.class,
                () -> service.create(createRequest(new BigDecimal("10000"),
                        new BigDecimal("10000"), 5)));
    }

    @Test
    void createWithOfferPriceGreaterThanPriceThrows() {
        assertThrows(BadRequestException.class,
                () -> service.create(createRequest(new BigDecimal("10000"),
                        new BigDecimal("12000"), 5)));
    }

    @Test
    void createWithNegativeStockThrows() {
        assertThrows(BadRequestException.class,
                () -> service.create(createRequest(new BigDecimal("10000"), null, -1)));
    }

    @Test
    void createWithUnknownFamiliaThrowsBadRequest() {
        when(familiaOlfativaRepository.findById(1L)).thenReturn(Optional.empty());

        assertThrows(BadRequestException.class,
                () -> service.create(createRequest(new BigDecimal("10000"), null, 5)));
    }

    @Test
    void createDuplicateThrowsConflict() {
        when(familiaOlfativaRepository.findById(1L)).thenReturn(Optional.of(familia()));
        when(perfumeRepository.countSameProduct("Aqua", "Marca", 100, -1L)).thenReturn(1L);

        assertThrows(ConflictException.class,
                () -> service.create(createRequest(new BigDecimal("10000"), null, 5)));
    }

    @Test
    void createPersistsValidPerfume() {
        when(familiaOlfativaRepository.findById(1L)).thenReturn(Optional.of(familia()));
        when(perfumeRepository.countSameProduct("Aqua", "Marca", 100, -1L)).thenReturn(0L);
        when(perfumeRepository.save(any(Perfume.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PerfumeResponse response =
                service.create(createRequest(new BigDecimal("10000"), new BigDecimal("8000"), 5));

        assertEquals("Aqua", response.nombre());
        assertEquals("Marca", response.marca());
        assertEquals(new BigDecimal("8000.00"), response.precioOferta());
        assertEquals(5, response.stock());
        assertFalse(response.conFoto());
        verify(perfumeRepository).save(any(Perfume.class));
    }

    @Test
    void updateMissingThrowsNotFound() {
        when(perfumeRepository.findById(10L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.update(10L, updateRequest()));
    }

    @Test
    void updateRejectsDuplicateProductOfAnotherPerfume() {
        when(perfumeRepository.findById(10L)).thenReturn(Optional.of(perfume()));
        when(familiaOlfativaRepository.findById(1L)).thenReturn(Optional.of(familia()));
        when(perfumeRepository.countSameProduct("Aqua", "Marca", 100, 10L)).thenReturn(1L);

        assertThrows(ConflictException.class, () -> service.update(10L, updateRequest()));
    }

    @Test
    void updateStockNegativeThrows() {
        assertThrows(BadRequestException.class, () -> service.updateStock(10L, -3));
    }

    @Test
    void updateStockMissingThrowsNotFound() {
        when(perfumeRepository.findById(10L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.updateStock(10L, 3));
    }

    @Test
    void updateStockPersistsNewValue() {
        Perfume perfume = perfume();
        when(perfumeRepository.findById(10L)).thenReturn(Optional.of(perfume));
        when(perfumeRepository.save(any(Perfume.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PerfumeResponse response = service.updateStock(10L, 0);

        assertEquals(0, response.stock());
        verify(perfumeRepository).save(perfume);
    }

    @Test
    void etiquetasOnlyChangeProvidedFlags() {
        Perfume perfume = perfume();
        when(perfumeRepository.findById(10L)).thenReturn(Optional.of(perfume));
        when(perfumeRepository.save(any(Perfume.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PerfumeResponse response = service.updateEtiquetas(10L,
                new EtiquetaUpdateRequest(true, null));

        assertTrue(response.destacado());
        assertFalse(response.nuevo());
    }

    @Test
    void deleteMissingThrowsNotFound() {
        when(perfumeRepository.findById(10L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.delete(10L));
    }

    @Test
    void deleteRemovesPerfume() {
        Perfume perfume = perfume();
        when(perfumeRepository.findById(10L)).thenReturn(Optional.of(perfume));

        service.delete(10L);

        verify(perfumeRepository).delete(perfume);
    }

    @Test
    void metricasAggregatesTotals() {
        when(perfumeRepository.count()).thenReturn(12L);
        when(perfumeRepository.countByStock(0)).thenReturn(3L);
        when(perfumeRepository.sumStock()).thenReturn(45L);

        var metricas = service.getMetricas();

        assertEquals(12L, metricas.totalPerfumes());
        assertEquals(3L, metricas.agotados());
        assertEquals(45L, metricas.totalUnidades());
    }
}
