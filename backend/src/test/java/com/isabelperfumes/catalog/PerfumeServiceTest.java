package com.isabelperfumes.catalog;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import com.isabelperfumes.catalog.dto.EtiquetaUpdateRequest;
import com.isabelperfumes.catalog.dto.PerfumeCreateRequest;
import com.isabelperfumes.catalog.dto.PerfumeResponse;
import com.isabelperfumes.catalog.dto.PerfumeUpdateRequest;
import com.isabelperfumes.common.BadRequestException;
import com.isabelperfumes.common.ConflictException;
import com.isabelperfumes.common.NotFoundException;
import com.isabelperfumes.catalog.Imagen;
import com.isabelperfumes.catalog.ImagenRepository;
import com.isabelperfumes.media.ImageDeletionEvent;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PerfumeServiceTest {

    private final PerfumeRepository perfumeRepository = mock(PerfumeRepository.class);
    private final FamiliaOlfativaRepository familiaOlfativaRepository = mock(FamiliaOlfativaRepository.class);
    private final ImagenRepository imagenRepository = mock(ImagenRepository.class);
    private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);

    private final PerfumeService service =
            new PerfumeService(perfumeRepository, familiaOlfativaRepository, imagenRepository,
                    eventPublisher);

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
    void createTrimsNombreAndMarca() {
        when(familiaOlfativaRepository.findById(1L)).thenReturn(Optional.of(familia()));
        when(perfumeRepository.countSameProduct("Bleu de Chanel EDP", "Chanel", 100, -1L))
                .thenReturn(0L);
        when(perfumeRepository.save(any(Perfume.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        PerfumeCreateRequest request = new PerfumeCreateRequest(
                "  Bleu de Chanel EDP  ", "  Chanel  ", false, null, 1L, Genero.HOMBRE, 100,
                Concentracion.EDT, new BigDecimal("125000"), null, 5, false, false, null);

        PerfumeResponse response = service.create(request);

        assertEquals("Bleu de Chanel EDP", response.nombre());
        assertEquals("Chanel", response.marca());
        verify(perfumeRepository)
                .countSameProduct("Bleu de Chanel EDP", "Chanel", 100, -1L);
    }

    @Test
    void createRejectsZeroPresentation() {
        PerfumeCreateRequest request = new PerfumeCreateRequest(
                "Aqua", "Marca", false, null, 1L, Genero.UNISEX, 0, Concentracion.EDT,
                new BigDecimal("10000"), null, 5, false, false, null);

        BadRequestException exception =
                assertThrows(BadRequestException.class, () -> service.create(request));

        assertEquals("La presentación debe ser mayor a 0 ml", exception.getMessage());
    }

    @Test
    void updateStockNullThrows() {
        when(perfumeRepository.findById(10L)).thenReturn(Optional.of(perfume()));
        BadRequestException exception =
                assertThrows(BadRequestException.class, () -> service.updateStock(10L, null));

        assertEquals("El stock no puede ser negativo", exception.getMessage());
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
        when(perfumeRepository.findById(10L)).thenReturn(Optional.of(perfume()));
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
    void deletePublishesImageDeletionEventsForImagesWithPublicId() {
        Perfume perfume = perfume();
        when(perfumeRepository.findById(10L)).thenReturn(Optional.of(perfume));
        Imagen conPublicId = new Imagen(perfume,
                "https://res.cloudinary.com/demo/image/upload/aqua-100-1.jpg",
                "isabel-perfumes/aqua-100-1", 0, true);
        Imagen sinPublicId = new Imagen(perfume,
                "https://res.cloudinary.com/demo/image/upload/aqua-100-2.jpg",
                null, 1, false);
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(10L))
                .thenReturn(List.of(conPublicId, sinPublicId));

        service.delete(10L);

        // Solo las imágenes con publicId generan evento de borrado remoto.
        verify(eventPublisher, times(1))
                .publishEvent(any(ImageDeletionEvent.class));
        verify(eventPublisher).publishEvent(new ImageDeletionEvent("isabel-perfumes/aqua-100-1"));
        verify(perfumeRepository).delete(perfume);
    }

    @Test
    void deletePerfumeWithoutImagesDoesNotPublishEvents() {
        Perfume perfume = perfume();
        when(perfumeRepository.findById(10L)).thenReturn(Optional.of(perfume));
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(10L)).thenReturn(List.of());

        service.delete(10L);

        verify(eventPublisher, never()).publishEvent(any(ImageDeletionEvent.class));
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

    @Test
    void getByIdReturnsConFotoAndFamilia() {
        when(perfumeRepository.findById(10L)).thenReturn(Optional.of(perfume()));
        when(imagenRepository.findPerfumeIdsWithImagen(List.of(10L)))
                .thenReturn(List.of(10L));

        PerfumeResponse response = service.getById(10L);

        assertEquals("Aqua", response.nombre());
        assertTrue(response.conFoto());
        assertEquals(1L, response.familiaId());
        assertEquals("Fresca", response.familiaNombre());
    }

    @Test
    void getByIdMissingThrowsNotFound() {
        when(perfumeRepository.findById(99L)).thenReturn(Optional.empty());

        NotFoundException exception =
                assertThrows(NotFoundException.class, () -> service.getById(99L));

        assertEquals("Perfume no encontrado", exception.getMessage());
    }

    @Test
    void updatePersistsEveryField() {
        Perfume perfume = perfume();
        FamiliaOlfativa amaderada = new FamiliaOlfativa("Amaderada");
        amaderada.setId(2L);
        when(perfumeRepository.findById(10L)).thenReturn(Optional.of(perfume));
        when(familiaOlfativaRepository.findById(2L)).thenReturn(Optional.of(amaderada));
        when(perfumeRepository.countSameProduct("Bleu de Chanel EDP", "Chanel", 150, 10L))
                .thenReturn(0L);
        when(perfumeRepository.save(any(Perfume.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(imagenRepository.findPerfumeIdsWithImagen(List.of(10L))).thenReturn(List.of());

        PerfumeUpdateRequest request = new PerfumeUpdateRequest(
                "Bleu de Chanel EDP", "Chanel", true, "Amaderado intenso", 2L,
                Genero.HOMBRE, 150, Concentracion.PARFUM, new BigDecimal("125000"),
                new BigDecimal("99999"), 7, true, true, "Cedro, sándalo y ámbar");

        PerfumeResponse response = service.update(10L, request);

        assertEquals("Bleu de Chanel EDP", response.nombre());
        assertEquals("Chanel", response.marca());
        assertTrue(response.replica());
        assertEquals("Amaderado intenso", response.descripcion());
        assertEquals(2L, response.familiaId());
        assertEquals("Amaderada", response.familiaNombre());
        assertEquals(Genero.HOMBRE, response.genero());
        assertEquals(150, response.presentacionMl());
        assertEquals(Concentracion.PARFUM, response.concentracion());
        assertEquals(new BigDecimal("125000.00"), response.precio());
        assertEquals(new BigDecimal("99999.00"), response.precioOferta());
        assertEquals(7, response.stock());
        assertTrue(response.destacado());
        assertTrue(response.nuevo());
        assertEquals("Cedro, sándalo y ámbar", response.piramideOlfativa());
        assertFalse(response.conFoto());

        verify(perfumeRepository).save(perfume);
        // La entidad existente se actualiza en memoria antes de persistir.
        assertEquals("Bleu de Chanel EDP", perfume.getNombre());
        assertEquals(2L, perfume.getFamiliaOlfativa().getId());
    }
}
