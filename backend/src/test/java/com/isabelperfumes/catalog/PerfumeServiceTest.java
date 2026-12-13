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
import com.isabelperfumes.common.PageResponse;
import com.isabelperfumes.imagen.Imagen;
import com.isabelperfumes.imagen.ImagenRepository;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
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

    @Test
    @SuppressWarnings("unchecked")
    void listFiltersBySearchFamiliaGeneroStockAndConFoto() {
        Perfume perfume = perfume();
        when(perfumeRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(perfume), PageRequest.of(0, 24), 1));
        when(familiaOlfativaRepository.findAllById(any()))
                .thenReturn(List.of(familia()));
        when(imagenRepository.findPerfumeIdsWithImagen(List.of(10L)))
                .thenReturn(List.of(10L));

        PageResponse<PerfumeResponse> page = service.list("Aqua", 1L, Genero.UNISEX,
                StockFilter.DISPONIBLE, true, 0, 24);

        assertEquals(1, page.content().size());
        assertTrue(page.content().get(0).conFoto());
        assertEquals(1L, page.content().get(0).familiaId());
        assertEquals("Fresca", page.content().get(0).familiaNombre());

        ArgumentCaptor<Specification<Perfume>> specCaptor =
                ArgumentCaptor.forClass(Specification.class);
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(perfumeRepository).findAll(specCaptor.capture(), pageableCaptor.capture());

        Pageable pageable = pageableCaptor.getValue();
        assertEquals(0, pageable.getPageNumber());
        assertEquals(24, pageable.getPageSize());
        Sort.Order order = pageable.getSort().getOrderFor("createdAt");
        assertNotNull(order, "El listado admin debe ordenar por createdAt");
        assertEquals(Sort.Direction.DESC, order.getDirection());

        assertSpecificationAppliesFilters(specCaptor.getValue(), 1L, Genero.UNISEX);
    }

    @Test
    void listClampsPageAndSize() {
        when(perfumeRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<Perfume>(List.of()));

        service.list(null, null, null, null, null, -5, 500);
        service.list(null, null, null, null, null, 0, 0);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(perfumeRepository, times(2))
                .findAll(any(Specification.class), pageableCaptor.capture());
        List<Pageable> pageables = pageableCaptor.getAllValues();

        assertEquals(0, pageables.get(0).getPageNumber());
        assertEquals(100, pageables.get(0).getPageSize());
        assertEquals(0, pageables.get(1).getPageNumber());
        assertEquals(1, pageables.get(1).getPageSize());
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

    /**
     * Evalúa la Specification capturada contra mocks de Criteria para comprobar
     * que realmente se traducen el buscador y todos los filtros pedidos.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void assertSpecificationAppliesFilters(Specification<Perfume> specification,
                                                          Long familiaId, Genero genero) {
        CriteriaBuilder cb = mock(CriteriaBuilder.class);
        CriteriaQuery<?> query = mock(CriteriaQuery.class);
        Root<Perfume> root = mock(Root.class);
        Path<Object> path = mock(Path.class);
        when(root.get(anyString())).thenReturn(path);
        when(path.get(anyString())).thenReturn(path);

        Subquery<Long> subquery = mock(Subquery.class);
        when(query.subquery(Long.class)).thenReturn(subquery);
        Root<Imagen> imagenRoot = mock(Root.class);
        when(subquery.from(Imagen.class)).thenReturn(imagenRoot);
        when(imagenRoot.get(anyString())).thenReturn(path);
        when(subquery.select(any())).thenReturn(subquery);
        when(subquery.where(any(Predicate[].class))).thenReturn(subquery);

        specification.toPredicate(root, query, cb);

        // Buscador: nombre y marca con like.
        verify(cb, times(2)).like(any(), anyString());
        // Filtros de familia y género.
        verify(cb).equal(any(), eq(familiaId));
        verify(cb).equal(any(), eq(genero));
        // Stock DISPONIBLE: stock > 0.
        verify(cb).greaterThan(any(Expression.class), eq(0));
        // conFoto=true: EXISTS sobre la subquery de imágenes (sin negarla).
        verify(query).subquery(Long.class);
        verify(cb).exists(subquery);
        verify(cb, never()).not(any());
    }
}
