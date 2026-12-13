package com.isabelperfumes.publicapi;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.springframework.data.domain.Sort;

import com.isabelperfumes.catalog.FamiliaOlfativa;
import com.isabelperfumes.catalog.FamiliaOlfativaRepository;
import com.isabelperfumes.catalog.PerfumeRepository;
import com.isabelperfumes.catalog.dto.FamiliaOlfativaResponse;

class PublicCatalogServiceTest {

    private final FamiliaOlfativaRepository familiaOlfativaRepository =
            mock(FamiliaOlfativaRepository.class);
    private final PerfumeRepository perfumeRepository = mock(PerfumeRepository.class);

    private final PublicCatalogService service =
            new PublicCatalogService(familiaOlfativaRepository, perfumeRepository);

    @Test
    void familiasAreRequestedSortedByNameAndMappedToDto() {
        FamiliaOlfativa floral = new FamiliaOlfativa("Floral");
        floral.setId(2L);
        FamiliaOlfativa citrica = new FamiliaOlfativa("Cítrica");
        citrica.setId(1L);
        when(familiaOlfativaRepository.findAll(any(Sort.class)))
                .thenReturn(List.of(floral, citrica));

        List<FamiliaOlfativaResponse> result = service.familias();

        assertEquals(List.of(2L, 1L),
                result.stream().map(FamiliaOlfativaResponse::id).toList());
        assertEquals(List.of("Floral", "Cítrica"),
                result.stream().map(FamiliaOlfativaResponse::nombre).toList());
        verify(familiaOlfativaRepository).findAll(Sort.by(Sort.Direction.ASC, "nombre"));
    }

    @Test
    void marcasDropsBlankValuesAndSortsAlphabeticallyIgnoringCase() {
        when(perfumeRepository.findMarcasDistinct())
                .thenReturn(Arrays.asList("Zara", " ", "adidas", null, "Nike"));

        List<String> result = service.marcas();

        assertEquals(List.of("adidas", "Nike", "Zara"), result);
    }
}
