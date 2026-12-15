package com.isabelperfumes.catalog;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.isabelperfumes.catalog.Perfume;
import com.isabelperfumes.catalog.PerfumeRepository;
import com.isabelperfumes.common.BadRequestException;
import com.isabelperfumes.common.ImageStorageException;
import com.isabelperfumes.common.NotFoundException;
import com.isabelperfumes.catalog.dto.ImagenOrdenRequest;
import com.isabelperfumes.catalog.dto.ImagenResponse;
import com.isabelperfumes.media.ImageStorage;
import com.isabelperfumes.media.StoredImage;
import com.isabelperfumes.media.ImageDeletionEvent;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Gestión de imágenes de un perfume: subida múltiple, borrado (también en
 * Cloudinary), reordenado y marcaje de principal.
 *
 * <p>Reglas: máximo 5 imágenes por perfume, tipos JPG/PNG/WEBP, máximo
 * 10 MB por archivo y una sola imagen principal por perfume.</p>
 *
 * <p>La lógica de invariantes (máximo 5, una principal, orden consistente)
 * vive en el agregado {@link Perfume}. El service carga el perfume,
 * aplica los métodos del agregado y persiste por cascade
 * (cascade=ALL, orphanRemoval=true del OneToMany).</p>
 */
@Service
@Transactional
public class ImagenService {

    static final int MAX_IMAGENES_POR_PERFUME = 5;
    static final long MAX_TAMANIO_BYTES = 10L * 1024 * 1024;

    private static final Set<String> TIPOS_CONTENIDO_PERMITIDOS =
            Set.of("image/jpeg", "image/jpg", "image/png", "image/webp");
    private static final Set<String> EXTENSIONES_PERMITIDAS =
            Set.of("jpg", "jpeg", "png", "webp");

    private final PerfumeRepository perfumeRepository;
    private final ImagenRepository imagenRepository;
    private final ImageStorage imageStorage;
    private final ApplicationEventPublisher eventPublisher;

    public ImagenService(PerfumeRepository perfumeRepository,
                         ImagenRepository imagenRepository,
                         ImageStorage imageStorage,
                         ApplicationEventPublisher eventPublisher) {
        this.perfumeRepository = perfumeRepository;
        this.imagenRepository = imagenRepository;
        this.imageStorage = imageStorage;
        this.eventPublisher = eventPublisher;
    }

    /** Sube una o varias imágenes. Devuelve las imágenes recién creadas. */
    public List<ImagenResponse> upload(Long perfumeId, List<MultipartFile> files) {
        Perfume perfume = perfumeRepository.findById(perfumeId)
                .orElseThrow(() -> new NotFoundException("Perfume no encontrado"));
        if (files == null || files.isEmpty()) {
            throw new BadRequestException("Debes adjuntar al menos una imagen");
        }
        for (MultipartFile file : files) {
            validateFile(file);
        }

        if (perfume.getImagenes().size() + files.size() > MAX_IMAGENES_POR_PERFUME) {
            throw new BadRequestException("Máximo " + MAX_IMAGENES_POR_PERFUME + " imágenes por perfume");
        }

        // Primero subir todo a Cloudinary; si algo falla, no se persiste nada
        // y se limpian las que ya se hayan subido (best effort).
        List<StoredImage> subidas = new ArrayList<>();
        try {
            subidas = uploadToStorage(files);
        } catch (RuntimeException e) {
            for (StoredImage stored : subidas) {
                try {
                    imageStorage.delete(stored.publicId());
                } catch (RuntimeException ignorada) {
                    // Limpieza best effort: no enmascara el error original.
                }
            }
            if (e instanceof ImageStorageException) {
                throw e;
            }
            throw new ImageStorageException("No se pudo subir la imagen al servicio de imágenes", e);
        }

// Agregar imágenes a través del agregado Perfume (valida invariantes:
        // máximo 5, orden siguiente, principal si es primera)
        for (int i = 0; i < subidas.size(); i++) {
            StoredImage stored = subidas.get(i);
            perfume.addImagen(stored.url(), stored.publicId());
        }

        // Persistir por cascade (cascade=ALL, orphanRemoval=true del OneToMany)
        Perfume saved = perfumeRepository.save(perfume);
        // Devolver solo las imágenes recién creadas (no todas las del perfume)
        int start = Math.max(0, saved.getImagenes().size() - files.size());
        return toResponses(saved.getImagenes().subList(start, saved.getImagenes().size()));
    }

    /** Borra la imagen de la BD y también de Cloudinary (por public_id). */
    public void delete(Long imagenId) {
        // Obtener la imagen y su publicId para el evento (antes de que cascade la elimine)
        Imagen imagen = imagenRepository.findById(imagenId)
                .orElseThrow(() -> new NotFoundException("Imagen no encontrada"));
        Long perfumeId = imagen.getPerfume().getId();
        String publicId = imagen.getPublicId();

        // Usar el agregado para remover (valida invariantes: si era principal,
        // promociona la de menor orden)
        Perfume perfume = perfumeRepository.findById(perfumeId)
                .orElseThrow(() -> new NotFoundException("Perfume no encontrado"));
        perfume.removeImagen(imagenId);

        // Persistir por cascade (orphanRemoval=true eliminará la fila de la BD)
        perfumeRepository.save(perfume);

        // Publicar evento para que la eliminación en Cloudinary ocurra después
        // del commit de la transacción.
        // Si la transacción revierte, la eliminación remota tampoco se ejecuta.
        if (publicId != null && !publicId.isBlank()) {
            eventPublisher.publishEvent(new ImageDeletionEvent(publicId));
        }
    }

    /** Reordena las imágenes y opcionalmente marca la principal. */
    public List<ImagenResponse> reorder(Long perfumeId, ImagenOrdenRequest request) {
        Perfume perfume = perfumeRepository.findById(perfumeId)
                .orElseThrow(() -> new NotFoundException("Perfume no encontrado"));

        // Validar que el perfume tiene imágenes
        List<Imagen> imagenesExistentes =
                imagenRepository.findByPerfumeIdOrderByOrdenAsc(perfumeId);
        if (imagenesExistentes.isEmpty()) {
            throw new BadRequestException("El perfume no tiene imágenes para reordenar");
        }

        // Usar el agregado para reordenar (valida duplicados, IDs inválidos, etc.)
        perfume.reorderImagenes(request.imagenIds(), request.principalId());

        // Persistir por cascade
        Perfume saved = perfumeRepository.save(perfume);
        return toResponses(saved.getImagenes());
    }

    /** Devuelve la lista de imágenes de un perfume. */
    @Transactional(readOnly = true)
    public List<ImagenResponse> list(Long perfumeId) {
        Perfume perfume = perfumeRepository.findById(perfumeId)
                .orElseThrow(() -> new NotFoundException("Perfume no encontrado"));
        return toResponses(perfume.getImagenes());
    }

    private Perfume findPerfume(Long id) {
        return perfumeRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Perfume no encontrado"));
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("No se recibió ningún archivo de imagen");
        }
        if (file.getSize() > MAX_TAMANIO_BYTES) {
            throw new BadRequestException("Cada imagen puede pesar como máximo 10 MB");
        }
        if (!isTipoPermitido(file)) {
            throw new BadRequestException(
                    "Tipo de archivo no permitido. Usá JPG, PNG o WEBP");
        }
    }

    private boolean isTipoPermitido(MultipartFile file) {
        String contentType = file.getContentType();
        if (contentType != null
                && TIPOS_CONTENIDO_PERMITIDOS.contains(contentType.toLowerCase(Locale.ROOT))) {
            return true;
        }
        // Fallback por extensión: algunos navegadores envían content-type genérico.
        String nombre = file.getOriginalFilename();
        if (nombre == null || !nombre.contains(".")) {
            return false;
        }
        String extension = nombre.substring(nombre.lastIndexOf('.') + 1)
                .toLowerCase(Locale.ROOT);
        return EXTENSIONES_PERMITIDAS.contains(extension);
    }

    private List<StoredImage> uploadToStorage(List<MultipartFile> files) {
        List<StoredImage> subidas = new ArrayList<>();
        try {
            for (MultipartFile file : files) {
                subidas.add(imageStorage.upload(file));
            }
        } catch (RuntimeException e) {
            for (StoredImage stored : subidas) {
                try {
                    imageStorage.delete(stored.publicId());
                } catch (RuntimeException ignorada) {
                    // Limpieza best effort: no enmascara el error original.
                }
            }
            if (e instanceof ImageStorageException) {
                throw e;
            }
            throw new ImageStorageException("No se pudo subir la imagen al servicio de imágenes", e);
        }
        return subidas;
    }

    private List<ImagenResponse> toResponses(List<Imagen> imagenes) {
        return imagenes.stream().map(this::toResponse).toList();
    }

    private ImagenResponse toResponse(Imagen imagen) {
        return new ImagenResponse(imagen.getId(), imagen.getUrl(),
                imagen.getOrden(), imagen.isPrincipal());
    }
}