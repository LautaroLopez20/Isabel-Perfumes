package com.isabelperfumes.catalog;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.isabelperfumes.catalog.dto.PerfumeResponse;
import com.isabelperfumes.common.PageResponse;

@Service
@Transactional(readOnly = true)
public class AdminPerfumeQueryService {

    private final PerfumeRepository perfumeRepository;
    private final FamiliaOlfativaRepository familiaOlfativaRepository;
    private final ImagenRepository imagenRepository;

    public AdminPerfumeQueryService(PerfumeRepository perfumeRepository,
                                     FamiliaOlfativaRepository familiaOlfativaRepository,
                                     ImagenRepository imagenRepository) {
        this.perfumeRepository = perfumeRepository;
        this.familiaOlfativaRepository = familiaOlfativaRepository;
        this.imagenRepository = imagenRepository;
    }

    public PageResponse<PerfumeResponse> list(String search, Long familiaId, Genero genero,
                                              StockFilter stock, Boolean conFoto, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));

        boolean stockDisponible = stock == StockFilter.DISPONIBLE;
        boolean stockAgotado = stock == StockFilter.AGOTADO;

        String searchPattern = (search != null && !search.isBlank())
                ? "%" + search.trim().toLowerCase() + "%"
                : null;

        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));

        Page<Perfume> pagePerfumes = perfumeRepository.findAllAdminWithFilters(
                searchPattern, familiaId, genero, stockDisponible, stockAgotado, conFoto, pageable);

        List<Perfume> content = pagePerfumes.getContent();

        // Batch load families by ID
        Map<Long, FamiliaOlfativa> familias = loadFamilias(content);

        // Batch load conFoto existence by perfume IDs (SQL EXISTS already applied by repo,
        // but we re-check here for the DTO field when conFoto filter was not specified)
        Map<Long, Boolean> conFotoMap = loadConFotoExists(content);

        List<PerfumeResponse> dtoContent = content.stream()
                .map(perfume -> toResponse(perfume, familias.get(perfume.getFamiliaOlfativa().getId()), conFotoMap.get(perfume.getId())))
                .toList();

        return new PageResponse<>(dtoContent, safePage, safeSize,
                pagePerfumes.getTotalElements(), pagePerfumes.getTotalPages());
    }

    // ---- private helpers ----

    private Map<Long, FamiliaOlfativa> loadFamilias(List<Perfume> perfumes) {
        if (perfumes.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = perfumes.stream()
                .map(perfume -> perfume.getFamiliaOlfativa().getId())
                .distinct()
                .toList();
        Map<Long, FamiliaOlfativa> familias = new HashMap<>();
        familiaOlfativaRepository.findAllById(ids).forEach(f -> familias.put(f.getId(), f));
        return familias;
    }

    private Map<Long, Boolean> loadConFotoExists(List<Perfume> perfumes) {
        if (perfumes.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = perfumes.stream()
                .map(Perfume::getId)
                .toList();
        List<Long> conFotoIds = imagenRepository.findPerfumeIdsWithImagen(ids);
        Map<Long, Boolean> result = new HashMap<>();
        for (Long id : ids) {
            result.put(id, conFotoIds.contains(id));
        }
        return result;
    }

    private PerfumeResponse toResponse(Perfume perfume, FamiliaOlfativa familia, boolean conFoto) {
        return new PerfumeResponse(
                perfume.getId(),
                perfume.getNombre(),
                perfume.getMarca(),
                perfume.isReplica(),
                perfume.getDescripcion(),
                familia != null ? familia.getId() : null,
                familia != null ? familia.getNombre() : null,
                perfume.getGenero(),
                perfume.getPresentacionMl(),
                perfume.getConcentracion(),
                perfume.getPrecio(),
                perfume.getPrecioOferta(),
                perfume.getStock(),
                perfume.isDestacado(),
                perfume.isNuevo(),
                perfume.getPiramideOlfativa(),
                conFoto,
                perfume.getCreatedAt(),
                perfume.getUpdatedAt());
    }
}