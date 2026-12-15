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
import com.isabelperfumes.catalog.Imagen;
import com.isabelperfumes.catalog.ImagenRepository;
import com.isabelperfumes.media.ImageDeletionEvent;

import org.springframework.context.ApplicationEventPublisher;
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
    private final ApplicationEventPublisher eventPublisher;

    public PerfumeService(PerfumeRepository perfumeRepository,
                          FamiliaOlfativaRepository familiaOlfativaRepository,
                          ImagenRepository imagenRepository,
                          ApplicationEventPublisher eventPublisher) {
        this.perfumeRepository = perfumeRepository;
        this.familiaOlfativaRepository = familiaOlfativaRepository;
        this.imagenRepository = imagenRepository;
        this.eventPublisher = eventPublisher;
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
        perfume.updateDetails(nombre, marca, request.replica(), request.descripcion(),
                familia, request.genero(), request.presentacionMl(), request.concentracion(),
                precio, precioOferta, request.stock(), request.destacado(), request.nuevo(),
                request.piramideOlfativa());
        Perfume saved = perfumeRepository.save(perfume);
        return toResponse(saved, familia, hasImage(saved.getId()));
    }

    public PerfumeResponse updateStock(Long id, Integer stock) {
        Perfume perfume = find(id);
        perfume.updateStock(stock);
        Perfume saved = perfumeRepository.save(perfume);
        return toResponse(saved, saved.getFamiliaOlfativa(), hasImage(saved.getId()));
    }

    public PerfumeResponse updateEtiquetas(Long id, EtiquetaUpdateRequest request) {
        Perfume perfume = find(id);
        perfume.applyTags(request.destacado(), request.nuevo());
        Perfume saved = perfumeRepository.save(perfume);
        return toResponse(saved, saved.getFamiliaOlfativa(), hasImage(saved.getId()));
    }

    public void delete(Long id) {
        Perfume perfume = find(id);
        // Publicar eventos de eliminación de imágenes ANTES de borrar el perfume.
        // El cascade de JPA borra las filas de la BD, pero queremos que Cloudinary
        // también borre los assets después del commit. Si la transacción revierte,
        // la eliminación remota no se ejecuta.
        List<Imagen> imagenes = imagenRepository.findByPerfumeIdOrderByOrdenAsc(perfume.getId());
        for (Imagen img : imagenes) {
            String publicId = img.getPublicId();
            if (publicId != null && !publicId.isBlank()) {
                eventPublisher.publishEvent(new ImageDeletionEvent(publicId));
            }
        }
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
