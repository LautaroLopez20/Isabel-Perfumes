package com.isabelperfumes.publicapi;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.isabelperfumes.common.NotFoundException;
import com.isabelperfumes.common.PageResponse;

import com.isabelperfumes.catalog.Concentracion;
import com.isabelperfumes.catalog.FamiliaOlfativa;
import com.isabelperfumes.catalog.Genero;
import com.isabelperfumes.catalog.Perfume;
import com.isabelperfumes.publicapi.dto.PublicPerfumeResponse;
import com.isabelperfumes.catalog.Imagen;
import com.isabelperfumes.catalog.PerfumeRepository;
import com.isabelperfumes.catalog.FamiliaOlfativaRepository;
import com.isabelperfumes.catalog.ImagenRepository;

@Service
@Transactional(readOnly = true)
public class PublicPerfumeQueryService {

    private static final int MAX_DESTACADOS_LIMIT = 8;

    private final PerfumeRepository perfumeRepository;
    private final FamiliaOlfativaRepository familiaOlfativaRepository;
    private final ImagenRepository imagenRepository;

    public PublicPerfumeQueryService(PerfumeRepository perfumeRepository,
                                     FamiliaOlfativaRepository familiaOlfativaRepository,
                                     ImagenRepository imagenRepository) {
        this.perfumeRepository = perfumeRepository;
        this.familiaOlfativaRepository = familiaOlfativaRepository;
        this.imagenRepository = imagenRepository;
    }

    /**
     * Catálogo paginado con todos los filtros opcionales.
     * El orden y la paginación los hace el repositorio con ORDER BY en SQL.
     * Filtros: search (nombre/marca), familiaId, genero, marca, disponible SOLO cuando true,
     * oferta, replica.
     */
    public PageResponse<PublicPerfumeResponse> list(String search, Long familiaId, Genero genero,
            String marca, Boolean disponible, Boolean oferta, Boolean replica,
            int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));

        String searchPattern = toSearchPattern(search);
        String marcaLower = toMarcaLower(marca);
        boolean disponibleOn = Boolean.TRUE.equals(disponible);
        boolean ofertaOn = Boolean.TRUE.equals(oferta);
        boolean replicaOn = Boolean.TRUE.equals(replica);

        Page<Perfume> pagePerfumes = perfumeRepository.findPublicWithOrder(
                searchPattern, familiaId, genero, marcaLower,
                disponibleOn, ofertaOn, replicaOn, Pageable.ofSize(safeSize).withPage(safePage));

        List<Perfume> content = pagePerfumes.getContent();
        long totalElements = pagePerfumes.getTotalElements();
        int totalPages = pagePerfumes.getTotalPages();

        // Batch load families and images by IDs from this page
        Map<Long, FamiliaOlfativa> familias = loadFamilias(content);
        Map<Long, List<Imagen>> imagenes = loadImagenes(content);

        List<PublicPerfumeResponse> dtoContent = content.stream()
                .map(perfume -> toResponse(perfume, familias, imagenes))
                .toList();

        return new PageResponse<>(dtoContent, safePage, safeSize, totalElements, totalPages);
    }

    /**
     * Hasta 8 destacados con stock disponible, ordenados por createdAt DESC, id DESC
     * en SQL (el repositorio aplica el mismo ORDER BY restringido a stock>0 y destacado=true).
     */
    public List<PublicPerfumeResponse> destacados(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, MAX_DESTACADOS_LIMIT));

        List<Perfume> top = perfumeRepository.findByDestacadoTrueAndStockGreaterThan(0);

        // Take only the first 'safeLimit' from what the repo returns (already filtered by DB)
        if (top.size() > safeLimit) {
            top = top.subList(0, safeLimit);
        }

        Map<Long, FamiliaOlfativa> familias = loadFamilias(top);
        Map<Long, List<Imagen>> imagenes = loadImagenes(top);

        return top.stream()
                .map(perfume -> toResponse(perfume, familias, imagenes))
                .toList();
    }

    /** Detalle de una presentación; 404 si no existe. */
    public PublicPerfumeResponse getById(Long id) {
        Perfume perfume = perfumeRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Perfume no encontrado"));
        Map<Long, FamiliaOlfativa> familias = loadFamilias(List.of(perfume));
        Map<Long, List<Imagen>> imagenes = loadImagenes(List.of(perfume));
        return toResponse(perfume, familias, imagenes);
    }

    // ---- private helpers ----

    private String toSearchPattern(String search) {
        if (search == null || search.isBlank()) {
            return null;
        }
        return "%" + search.trim().toLowerCase(java.util.Locale.ROOT) + "%";
    }

    private String toMarcaLower(String marca) {
        if (marca == null || marca.isBlank()) {
            return null;
        }
        return marca.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private Map<Long, FamiliaOlfativa> loadFamilias(List<Perfume> perfumes) {
        if (perfumes.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = perfumes.stream()
                .map(perfume -> perfume.getFamiliaOlfativa().getId())
                .distinct()
                .toList();
        Map<Long, FamiliaOlfativa> familias = new java.util.HashMap<>();
        familiaOlfativaRepository.findAllById(ids).forEach(f -> familias.put(f.getId(), f));
        return familias;
    }

    private Map<Long, List<Imagen>> loadImagenes(List<Perfume> perfumes) {
        if (perfumes.isEmpty()) {
            return Map.of();
        }
        List<Long> perfumeIds = perfumes.stream()
                .map(Perfume::getId)
                .toList();
        List<Imagen> all = imagenRepository.findByPerfumeIds(perfumeIds);
        return all.stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        imagen -> imagen.getPerfume().getId()));
    }

    private PublicPerfumeResponse toResponse(Perfume perfume,
                                             Map<Long, FamiliaOlfativa> familias,
                                             Map<Long, List<Imagen>> imagenes) {
        Long familiaId = perfume.getFamiliaOlfativa().getId();
        String familiaNombre = familiaId != null && familias.containsKey(familiaId)
                ? familias.get(familiaId).getNombre()
                : perfume.getFamiliaOlfativa().getNombre();

        PublicPerfumeResponse.FamiliaRef familiaRef = new PublicPerfumeResponse.FamiliaRef(familiaId, familiaNombre);

        List<Imagen> perfumeImagenes = imagenes.getOrDefault(perfume.getId(), List.of());
        List<PublicPerfumeResponse.ImagenRef> imagenRefs = perfumeImagenes.stream()
                .map(imagen -> new PublicPerfumeResponse.ImagenRef(imagen.getUrl(), imagen.isPrincipal()))
                .toList();

        return new PublicPerfumeResponse(
                perfume.getId(),
                perfume.getNombre(),
                perfume.getMarca(),
                perfume.isReplica(),
                perfume.getDescripcion(),
                familiaRef,
                perfume.getGenero(),
                perfume.getPresentacionMl(),
                perfume.getConcentracion(),
                perfume.getPrecio(),
                perfume.getPrecioOferta(),
                perfume.getStock() != null && perfume.getStock() > 0,
                perfume.isDestacado(),
                perfume.isNuevo(),
                perfume.getPiramideOlfativa(),
                imagenRefs,
                perfume.getCreatedAt());
    }
}