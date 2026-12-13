package com.isabelperfumes.publicapi;

import java.util.List;

import com.isabelperfumes.catalog.FamiliaOlfativaRepository;
import com.isabelperfumes.catalog.PerfumeRepository;
import com.isabelperfumes.catalog.dto.FamiliaOlfativaResponse;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Metadatos públicos del catálogo: familias olfativas y marcas.
 */
@Service
@Transactional(readOnly = true)
public class PublicCatalogService {

    private final FamiliaOlfativaRepository familiaOlfativaRepository;
    private final PerfumeRepository perfumeRepository;

    public PublicCatalogService(FamiliaOlfativaRepository familiaOlfativaRepository,
                                PerfumeRepository perfumeRepository) {
        this.familiaOlfativaRepository = familiaOlfativaRepository;
        this.perfumeRepository = perfumeRepository;
    }

    /** Familias ordenadas alfabéticamente por nombre. */
    public List<FamiliaOlfativaResponse> familias() {
        return familiaOlfativaRepository.findAll(Sort.by(Sort.Direction.ASC, "nombre"))
                .stream()
                .map(familia -> new FamiliaOlfativaResponse(familia.getId(), familia.getNombre()))
                .toList();
    }

    /** Marcas distintas y no vacías, en orden alfabético sin distinguir mayúsculas. */
    public List<String> marcas() {
        return perfumeRepository.findMarcasDistinct()
                .stream()
                .filter(marca -> marca != null && !marca.isBlank())
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }
}
