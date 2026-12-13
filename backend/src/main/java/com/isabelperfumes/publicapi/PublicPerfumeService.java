package com.isabelperfumes.publicapi;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import com.isabelperfumes.catalog.FamiliaOlfativa;
import com.isabelperfumes.catalog.FamiliaOlfativaRepository;
import com.isabelperfumes.catalog.Genero;
import com.isabelperfumes.catalog.Perfume;
import com.isabelperfumes.catalog.PerfumeRepository;
import com.isabelperfumes.common.NotFoundException;
import com.isabelperfumes.common.PageResponse;
import com.isabelperfumes.imagen.Imagen;
import com.isabelperfumes.imagen.ImagenRepository;
import com.isabelperfumes.publicapi.dto.PublicPerfumeResponse;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Catálogo público de solo lectura.
 *
 * <p>La query solo filtra; el orden obligatorio del dominio (disponibles
 * primero, agotados al final y, dentro de cada grupo, destacados → nuevos →
 * más recientes) y la paginación los aplica este servicio con un único
 * comparador, de modo que la regla vive en el backend y queda cubierta por
 * tests unitarios. El DTO se arma dentro de la transacción para poder tocar
 * familia e imágenes sin LazyInitializationException.
 */
@Service
@Transactional(readOnly = true)
public class PublicPerfumeService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_DESTACADOS_LIMIT = 8;

    /** Orden del catálogo: disponibles → agotados; destacado → nuevo → reciente. */
    private static final Comparator<Perfume> PUBLIC_ORDER = Comparator
            .comparing((Perfume perfume) -> perfume.getStock() == 0)
            .thenComparing(Perfume::isDestacado, Comparator.reverseOrder())
            .thenComparing(Perfume::isNuevo, Comparator.reverseOrder())
            .thenComparing(Perfume::getCreatedAt,
                    Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(Perfume::getId, Comparator.nullsLast(Comparator.reverseOrder()));

    private final PerfumeRepository perfumeRepository;
    private final FamiliaOlfativaRepository familiaOlfativaRepository;
    private final ImagenRepository imagenRepository;

    public PublicPerfumeService(PerfumeRepository perfumeRepository,
                                FamiliaOlfativaRepository familiaOlfativaRepository,
                                ImagenRepository imagenRepository) {
        this.perfumeRepository = perfumeRepository;
        this.familiaOlfativaRepository = familiaOlfativaRepository;
        this.imagenRepository = imagenRepository;
    }

    /**
     * Catálogo paginado con todos los filtros opcionales. Los filtros se
     * delegan en la query; el parámetro {@code disponible} solo se aplica
     * cuando llega en true (ausente o false no oculta nada).
     */
    public PageResponse<PublicPerfumeResponse> list(String search, Long familiaId, Genero genero,
            String marca, Boolean disponible, Boolean oferta, Boolean replica,
            int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, MAX_PAGE_SIZE));
        String searchPattern = toSearchPattern(search);
        String marcaLower = toMarcaLower(marca);
        boolean disponibleOn = Boolean.TRUE.equals(disponible);
        boolean ofertaOn = Boolean.TRUE.equals(oferta);
        boolean replicaOn = Boolean.TRUE.equals(replica);

        long total = perfumeRepository.countPublic(searchPattern, familiaId, genero, marcaLower,
                disponibleOn, ofertaOn, replicaOn);
        List<Perfume> matches = perfumeRepository.searchPublic(searchPattern, familiaId, genero,
                marcaLower, disponibleOn, ofertaOn, replicaOn);

        List<Perfume> ordered = matches.stream().sorted(PUBLIC_ORDER).toList();
        List<Perfume> pageContent = slice(ordered, (long) safePage * safeSize, safeSize);

        Map<Long, FamiliaOlfativa> familias = loadFamilias(pageContent);
        Map<Long, List<Imagen>> imagenes = loadImagenes(pageContent);
        List<PublicPerfumeResponse> content = pageContent.stream()
                .map(perfume -> toResponse(perfume, familias, imagenes))
                .toList();
        long totalPages = total == 0 ? 0 : (total + safeSize - 1) / safeSize;
        return new PageResponse<>(content, safePage, safeSize, total, (int) totalPages);
    }

    /** Hasta 8 destacados con stock, ordenados por createdAt DESC (desempate por id DESC). */
    public List<PublicPerfumeResponse> destacados(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, MAX_DESTACADOS_LIMIT));
        List<Perfume> top = perfumeRepository.findByDestacadoTrueAndStockGreaterThan(0)
                .stream()
                .sorted(Comparator
                        .comparing(Perfume::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(Perfume::getId, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(safeLimit)
                .toList();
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

    private String toSearchPattern(String search) {
        if (search == null || search.isBlank()) {
            return null;
        }
        return "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
    }

    private String toMarcaLower(String marca) {
        if (marca == null || marca.isBlank()) {
            return null;
        }
        return marca.trim().toLowerCase(Locale.ROOT);
    }

    private List<Perfume> slice(List<Perfume> ordered, long start, int size) {
        if (start >= ordered.size()) {
            return List.of();
        }
        int from = (int) start;
        int to = (int) Math.min(start + size, ordered.size());
        return ordered.subList(from, to);
    }

    private Map<Long, FamiliaOlfativa> loadFamilias(List<Perfume> perfumes) {
        if (perfumes.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = perfumes.stream()
                .map(perfume -> perfume.getFamiliaOlfativa().getId())
                .toList();
        Map<Long, FamiliaOlfativa> familias = new HashMap<>();
        for (FamiliaOlfativa familia : familiaOlfativaRepository.findAllById(ids)) {
            familias.put(familia.getId(), familia);
        }
        return familias;
    }

    private Map<Long, List<Imagen>> loadImagenes(List<Perfume> perfumes) {
        if (perfumes.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = perfumes.stream().map(Perfume::getId).toList();
        return imagenRepository.findByPerfumeIds(ids)
                .stream()
                .collect(Collectors.groupingBy(imagen -> imagen.getPerfume().getId()));
    }

    private PublicPerfumeResponse toResponse(Perfume perfume,
            Map<Long, FamiliaOlfativa> familias, Map<Long, List<Imagen>> imagenes) {
        FamiliaOlfativa familia = familias.get(perfume.getFamiliaOlfativa().getId());
        PublicPerfumeResponse.FamiliaRef familiaRef = familia == null
                ? new PublicPerfumeResponse.FamiliaRef(perfume.getFamiliaOlfativa().getId(),
                        perfume.getFamiliaOlfativa().getNombre())
                : new PublicPerfumeResponse.FamiliaRef(familia.getId(), familia.getNombre());
        List<PublicPerfumeResponse.ImagenRef> imagenRefs = imagenes
                .getOrDefault(perfume.getId(), List.of())
                .stream()
                .map(imagen -> new PublicPerfumeResponse.ImagenRef(imagen.getUrl(),
                        imagen.isPrincipal()))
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
