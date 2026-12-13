package com.isabelperfumes.catalog;

import java.util.List;
import java.util.Optional;

import com.isabelperfumes.catalog.dto.FamiliaOlfativaRequest;
import com.isabelperfumes.catalog.dto.FamiliaOlfativaResponse;
import com.isabelperfumes.common.ConflictException;
import com.isabelperfumes.common.NotFoundException;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Sort;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FamiliaOlfativaServiceTest {

    private final FamiliaOlfativaRepository familiaOlfativaRepository = mock(FamiliaOlfativaRepository.class);
    private final PerfumeRepository perfumeRepository = mock(PerfumeRepository.class);

    private final FamiliaOlfativaService service =
            new FamiliaOlfativaService(familiaOlfativaRepository, perfumeRepository);

    private FamiliaOlfativa familia() {
        return familia("Floral");
    }

    private FamiliaOlfativa familia(String nombre) {
        FamiliaOlfativa familia = new FamiliaOlfativa(nombre);
        familia.setId(2L);
        return familia;
    }

    @Test
    void listOrdersByName() {
        when(familiaOlfativaRepository.findAll(any(Sort.class)))
                .thenReturn(List.of(familia("Amaderada"), familia("Cítrica")));

        List<FamiliaOlfativaResponse> result = service.list();

        assertEquals(List.of("Amaderada", "Cítrica"),
                result.stream().map(FamiliaOlfativaResponse::nombre).toList());

        ArgumentCaptor<Sort> captor = ArgumentCaptor.forClass(Sort.class);
        verify(familiaOlfativaRepository).findAll(captor.capture());
        Sort.Order order = captor.getValue().getOrderFor("nombre");
        assertNotNull(order, "El listado de familias debe ordenarse por nombre");
        assertEquals(Sort.Direction.ASC, order.getDirection());
    }

    @Test
    void updatePersistsRenamedFamily() {
        FamiliaOlfativa familia = familia();
        when(familiaOlfativaRepository.findById(2L)).thenReturn(Optional.of(familia));
        when(familiaOlfativaRepository.existsByIdNotAndNombreIgnoreCase(2L, "Chipre"))
                .thenReturn(false);
        when(familiaOlfativaRepository.save(any(FamiliaOlfativa.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        FamiliaOlfativaResponse response =
                service.update(2L, new FamiliaOlfativaRequest("  Chipre  "));

        assertEquals("Chipre", response.nombre());
        assertEquals("Chipre", familia.getNombre());
        verify(familiaOlfativaRepository).save(familia);
    }

    @Test
    void createPersistsFamily() {
        when(familiaOlfativaRepository.existsByNombreIgnoreCase("Floral")).thenReturn(false);
        when(familiaOlfativaRepository.save(any(FamiliaOlfativa.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        FamiliaOlfativaResponse response = service.create(new FamiliaOlfativaRequest("Floral"));

        assertEquals("Floral", response.nombre());
    }

    @Test
    void createDuplicateNameThrowsConflict() {
        when(familiaOlfativaRepository.existsByNombreIgnoreCase("Floral")).thenReturn(true);

        assertThrows(ConflictException.class,
                () -> service.create(new FamiliaOlfativaRequest("Floral")));
    }

    @Test
    void updateMissingThrowsNotFound() {
        when(familiaOlfativaRepository.findById(2L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class,
                () -> service.update(2L, new FamiliaOlfativaRequest("Chipre")));
    }

    @Test
    void updateRenamingToNameUsedByAnotherThrowsConflict() {
        when(familiaOlfativaRepository.findById(2L)).thenReturn(Optional.of(familia()));
        when(familiaOlfativaRepository.existsByIdNotAndNombreIgnoreCase(2L, "Chipre"))
                .thenReturn(true);

        assertThrows(ConflictException.class,
                () -> service.update(2L, new FamiliaOlfativaRequest("Chipre")));
    }

    @Test
    void deleteInUseThrowsConflict() {
        when(familiaOlfativaRepository.findById(2L)).thenReturn(Optional.of(familia()));
        when(perfumeRepository.existsByFamiliaOlfativa_Id(2L)).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.delete(2L));
    }

    @Test
    void deleteMissingThrowsNotFound() {
        when(familiaOlfativaRepository.findById(2L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.delete(2L));
    }

    @Test
    void deleteUnusedFamilyRemovesIt() {
        FamiliaOlfativa familia = familia();
        when(familiaOlfativaRepository.findById(2L)).thenReturn(Optional.of(familia));
        when(perfumeRepository.existsByFamiliaOlfativa_Id(2L)).thenReturn(false);

        service.delete(2L);

        verify(familiaOlfativaRepository).delete(familia);
    }
}
