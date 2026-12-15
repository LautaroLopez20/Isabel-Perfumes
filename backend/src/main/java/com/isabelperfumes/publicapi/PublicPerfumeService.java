package com.isabelperfumes.publicapi;

import com.isabelperfumes.catalog.FamiliaOlfativa;
import com.isabelperfumes.catalog.FamiliaOlfativaRepository;
import com.isabelperfumes.catalog.Genero;
import com.isabelperfumes.catalog.Perfume;
import com.isabelperfumes.catalog.PerfumeRepository;
import com.isabelperfumes.common.NotFoundException;
import com.isabelperfumes.common.PageResponse;
import com.isabelperfumes.catalog.Imagen;
import com.isabelperfumes.catalog.ImagenRepository;
import com.isabelperfumes.publicapi.dto.PublicPerfumeResponse;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static java.util.stream.Collectors.groupingBy;

/**
 * Servicio de solo lectura para detalle de un perfume por ID.
 * La listado y los destacados ahora son gestionados por {@link PublicPerfumeQueryService}
 * con ORDER BY en SQL y paginación eficiente.
 */
@Service
@Transactional(readOnly = true)
public class PublicPerfumeService {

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
        List<Long> ids = perfumes.stream().map(Perfume::getId).toList();
        return imagenRepository.findByPerfumeIds(ids).stream()
                .collect(groupingBy(imagen -> imagen.getPerfume().getId()));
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