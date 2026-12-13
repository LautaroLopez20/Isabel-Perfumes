package com.isabelperfumes.catalog;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.isabelperfumes.catalog.dto.EtiquetaUpdateRequest;
import com.isabelperfumes.catalog.dto.MetricasResponse;
import com.isabelperfumes.catalog.dto.PerfumeCreateRequest;
import com.isabelperfumes.catalog.dto.PerfumeResponse;
import com.isabelperfumes.catalog.dto.PerfumeUpdateRequest;
import com.isabelperfumes.common.BadRequestException;
import com.isabelperfumes.common.ConflictException;
import com.isabelperfumes.common.NotFoundException;
import com.isabelperfumes.common.PageResponse;
import com.isabelperfumes.imagen.Imagen;
import com.isabelperfumes.imagen.ImagenRepository;

import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class PerfumeService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final long CREATE_EXCLUDED_ID = -1L;

    private final PerfumeRepository perfumeRepository;
    private final FamiliaOlfativaRepository familiaOlfativaRepository;
    private final ImagenRepository imagenRepository;

    public PerfumeService(PerfumeRepository perfumeRepository,
                          FamiliaOlfativaRepository familiaOlfativaRepository,
                          ImagenRepository imagenRepository) {
        this.perfumeRepository = perfumeRepository;
        this.familiaOlfativaRepository = familiaOlfativaRepository;
        this.imagenRepository = imagenRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<PerfumeResponse> list(String search, Long familiaId, Genero genero,
                                              StockFilter stock, Boolean conFoto, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, MAX_PAGE_SIZE));
        Page<Perfume> result = perfumeRepository.findAll(
                buildSpec(search, familiaId, genero, stock, conFoto),
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt")));
        List<Perfume> perfumes = result.getContent();
        Map<Long, FamiliaOlfativa> familias = loadFamilias(perfumes);
        Map<Long, Boolean> fotos = loadConFoto(perfumes);
        List<PerfumeResponse> content = perfumes.stream()
                .map(perfume -> toResponse(perfume,
                        familias.get(perfume.getFamiliaOlfativa().getId()),
                        fotos.getOrDefault(perfume.getId(), false)))
                .toList();
        return new PageResponse<>(content, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public PerfumeResponse getById(Long id) {
        Perfume perfume = find(id);
        return toResponse(perfume, perfume.getFamiliaOlfativa(), hasImage(perfume.getId()));
    }

    public PerfumeResponse create(PerfumeCreateRequest request) {
        // Normalizar precio y precioOferta a escala 2 antes de validar y persistir
        BigDecimal precio = request.precio().setScale(2, RoundingMode.HALF_UP);
        BigDecimal precioOferta = request.precioOferta() == null ? null : request.precioOferta().setScale(2, RoundingMode.HALF_UP);
        validate(precio, precioOferta, request.stock(), request.presentacionMl());
        String nombre = request.nombre().trim();
        String marca = request.marca().trim();
        FamiliaOlfativa familia = requireFamilia(request.familiaId());
        if (perfumeRepository.countSameProduct(nombre, marca, request.presentacionMl(),
                CREATE_EXCLUDED_ID) > 0) {
            throw new ConflictException("Ya existe un perfume con ese nombre, marca y presentación");
        }
        Perfume perfume = new Perfume(nombre, marca, request.replica(), request.descripcion(),
                familia, request.genero(), request.presentacionMl(), request.concentracion(),
                precio, precioOferta, request.stock(),
                request.destacado(), request.nuevo(), request.piramideOlfativa());
        Perfume saved = perfumeRepository.save(perfume);
        return toResponse(saved, familia, false);
    }

    public PerfumeResponse update(Long id, PerfumeUpdateRequest request) {
        Perfume perfume = find(id);
        // Normalizar precio y precioOferta a escala 2 antes de validar y persistir
        BigDecimal precio = request.precio().setScale(2, RoundingMode.HALF_UP);
        BigDecimal precioOferta = request.precioOferta() == null ? null : request.precioOferta().setScale(2, RoundingMode.HALF_UP);
        validate(precio, precioOferta, request.stock(), request.presentacionMl());
        String nombre = request.nombre().trim();
        String marca = request.marca().trim();
        FamiliaOlfativa familia = requireFamilia(request.familiaId());
        if (perfumeRepository.countSameProduct(nombre, marca, request.presentacionMl(), id) > 0) {
            throw new ConflictException("Ya existe un perfume con ese nombre, marca y presentación");
        }
        perfume.setNombre(nombre);
        perfume.setMarca(marca);
        perfume.setReplica(request.replica());
        perfume.setDescripcion(request.descripcion());
        perfume.setFamiliaOlfativa(familia);
        perfume.setGenero(request.genero());
        perfume.setPresentacionMl(request.presentacionMl());
        perfume.setConcentracion(request.concentracion());
        perfume.setPrecio(precio);
        perfume.setPrecioOferta(precioOferta);
        perfume.setStock(request.stock());
        perfume.setDestacado(request.destacado());
        perfume.setNuevo(request.nuevo());
        perfume.setPiramideOlfativa(request.piramideOlfativa());
        Perfume saved = perfumeRepository.save(perfume);
        return toResponse(saved, familia, hasImage(saved.getId()));
    }

    public PerfumeResponse updateStock(Long id, Integer stock) {
        if (stock == null || stock < 0) {
            throw new BadRequestException("El stock no puede ser negativo");
        }
        Perfume perfume = find(id);
        perfume.setStock(stock);
        Perfume saved = perfumeRepository.save(perfume);
        return toResponse(saved, saved.getFamiliaOlfativa(), hasImage(saved.getId()));
    }

    public PerfumeResponse updateEtiquetas(Long id, EtiquetaUpdateRequest request) {
        Perfume perfume = find(id);
        if (request.destacado() != null) {
            perfume.setDestacado(request.destacado());
        }
        if (request.nuevo() != null) {
            perfume.setNuevo(request.nuevo());
        }
        Perfume saved = perfumeRepository.save(perfume);
        return toResponse(saved, saved.getFamiliaOlfativa(), hasImage(saved.getId()));
    }

    public void delete(Long id) {
        Perfume perfume = find(id);
        perfumeRepository.delete(perfume);
    }

    @Transactional(readOnly = true)
    public MetricasResponse getMetricas() {
        long totalPerfumes = perfumeRepository.count();
        long agotados = perfumeRepository.countByStock(0);
        Long unidades = perfumeRepository.sumStock();
        return new MetricasResponse(totalPerfumes, agotados, unidades == null ? 0L : unidades);
    }

    private Perfume find(Long id) {
        return perfumeRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Perfume no encontrado"));
    }

    private FamiliaOlfativa requireFamilia(Long familiaId) {
        if (familiaId == null) {
            throw new BadRequestException("La familia olfativa es obligatoria");
        }
        return familiaOlfativaRepository.findById(familiaId)
                .orElseThrow(() -> new BadRequestException("La familia olfativa indicada no existe"));
    }

    private void validate(BigDecimal precio, BigDecimal precioOferta, Integer stock,
                          Integer presentacionMl) {
        PerfumeRules.validate(precio, precioOferta, stock, presentacionMl);
    }

    private boolean hasImage(Long perfumeId) {
        return !imagenRepository.findPerfumeIdsWithImagen(List.of(perfumeId)).isEmpty();
    }

    private Map<Long, FamiliaOlfativa> loadFamilias(List<Perfume> perfumes) {
        Set<Long> ids = new HashSet<>();
        for (Perfume perfume : perfumes) {
            ids.add(perfume.getFamiliaOlfativa().getId());
        }
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, FamiliaOlfativa> familias = new HashMap<>();
        for (FamiliaOlfativa familia : familiaOlfativaRepository.findAllById(ids)) {
            familias.put(familia.getId(), familia);
        }
        return familias;
    }

    private Map<Long, Boolean> loadConFoto(List<Perfume> perfumes) {
        if (perfumes.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = perfumes.stream().map(Perfume::getId).toList();
        Set<Long> conFoto = new HashSet<>(imagenRepository.findPerfumeIdsWithImagen(ids));
        Map<Long, Boolean> result = new HashMap<>();
        for (Long id : ids) {
            result.put(id, conFoto.contains(id));
        }
        return result;
    }

    private Specification<Perfume> buildSpec(String search, Long familiaId, Genero genero,
                                             StockFilter stock, Boolean conFoto) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("nombre")), pattern),
                        cb.like(cb.lower(root.get("marca")), pattern)));
            }
            if (familiaId != null) {
                predicates.add(cb.equal(root.get("familiaOlfativa").get("id"), familiaId));
            }
            if (genero != null) {
                predicates.add(cb.equal(root.get("genero"), genero));
            }
            if (stock == StockFilter.DISPONIBLE) {
                predicates.add(cb.greaterThan(root.get("stock"), 0));
            } else if (stock == StockFilter.AGOTADO) {
                predicates.add(cb.equal(root.get("stock"), 0));
            }
            if (conFoto != null) {
                Subquery<Long> subquery = query.subquery(Long.class);
                Root<Imagen> imagen = subquery.from(Imagen.class);
                subquery.select(imagen.get("id")).where(cb.equal(imagen.get("perfume"), root));
                predicates.add(conFoto ? cb.exists(subquery) : cb.not(cb.exists(subquery)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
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
