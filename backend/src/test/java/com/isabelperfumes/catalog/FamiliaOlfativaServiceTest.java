package com.isabelperfumes.catalog;

import java.util.Optional;

import com.isabelperfumes.catalog.dto.FamiliaOlfativaRequest;
import com.isabelperfumes.catalog.dto.FamiliaOlfativaResponse;
import com.isabelperfumes.common.ConflictException;
import com.isabelperfumes.common.NotFoundException;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
        FamiliaOlfativa familia = new FamiliaOlfativa("Floral");
        familia.setId(2L);
        return familia;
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
