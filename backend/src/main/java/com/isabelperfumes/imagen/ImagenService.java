package com.isabelperfumes.imagen;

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
import com.isabelperfumes.common.NotFoundException;
import com.isabelperfumes.imagen.dto.ImagenOrdenRequest;
import com.isabelperfumes.imagen.dto.ImagenResponse;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Gestión de imágenes de un perfume: subida múltiple, borrado (también en
 * Cloudinary), reordenado y marcaje de principal.
 *
 * <p>Reglas: máximo 5 imágenes por perfume, tipos JPG/PNG/WEBP, máximo
 * 10 MB por archivo y una sola imagen principal por perfume.</p>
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

    public ImagenService(PerfumeRepository perfumeRepository,
                         ImagenRepository imagenRepository,
                         ImageStorage imageStorage) {
        this.perfumeRepository = perfumeRepository;
        this.imagenRepository = imagenRepository;
        this.imageStorage = imageStorage;
    }

    /** Sube una o varias imágenes. Devuelve las imágenes recién creadas. */
    public List<ImagenResponse> upload(Long perfumeId, List<MultipartFile> files) {
        Perfume perfume = findPerfume(perfumeId);
        if (files == null || files.isEmpty()) {
            throw new BadRequestException("Debes adjuntar al menos una imagen");
        }
        for (MultipartFile file : files) {
            validateFile(file);
        }
        List<Imagen> existentes = imagenRepository.findByPerfumeIdOrderByOrdenAsc(perfumeId);
        if (existentes.size() + files.size() > MAX_IMAGENES_POR_PERFUME) {
            throw new BadRequestException(
                    "Máximo " + MAX_IMAGENES_POR_PERFUME + " imágenes por perfume");
        }

        // Primero subir todo a Cloudinary; si algo falla, no se persiste nada
        // y se limpian las que ya se hayan subido (best effort).
        List<StoredImage> subidas = uploadToStorage(files);

        List<Imagen> nuevas = new ArrayList<>();
        // max(orden) + 1: si hubo borrados quedan huecos y size() duplicaría
        // órdenes ya usados.
        int ordenBase = existentes.stream()
                .mapToInt(Imagen::getOrden)
                .max()
                .orElse(-1) + 1;
        for (int i = 0; i < subidas.size(); i++) {
            StoredImage stored = subidas.get(i);
            nuevas.add(new Imagen(perfume, stored.url(), stored.publicId(), ordenBase + i, false));
        }

        // Garantizar una sola principal: la que ya exista (o la de menor orden
        // si ninguna lo era); si el perfume no tenía imágenes, la primera nueva.
        List<Imagen> todas = new ArrayList<>(existentes);
        todas.addAll(nuevas);
        Imagen preferida = existentes.stream()
                .filter(Imagen::isPrincipal)
                .findFirst()
                .orElse(!existentes.isEmpty() ? existentes.get(0)
                        : (nuevas.isEmpty() ? null : nuevas.get(0)));
        ensureSinglePrincipal(todas, preferida);

        nuevas.forEach(imagenRepository::save);
        return toResponses(nuevas);
    }

    /** Borra la imagen de la BD y también de Cloudinary (por public_id). */
    public void delete(Long imagenId) {
        Imagen imagen = imagenRepository.findById(imagenId)
                .orElseThrow(() -> new NotFoundException("Imagen no encontrada"));
        Long perfumeId = imagen.getPerfume().getId();
        boolean eraPrincipal = imagen.isPrincipal();
        String publicId = imagen.getPublicId();

        List<Imagen> hermanas = imagenRepository.findByPerfumeIdOrderByOrdenAsc(perfumeId);
        List<Imagen> restantes = hermanas.stream()
                .filter(i -> !i.getId().equals(imagenId))
                .toList();

        // La BD tiene un índice único parcial (una sola principal por perfume):
        // hay que desmarcar la que se borra y persistirlo ANTES de promover a
        // otra, para no violar el índice de forma transitoria.
        if (eraPrincipal) {
            imagen.setPrincipal(false);
            imagenRepository.flush();
        }

        // Si era principal y quedan otras, promover la de menor orden.
        Imagen preferida;
        if (eraPrincipal) {
            preferida = restantes.stream()
                    .min(Comparator.comparing(Imagen::getOrden))
                    .orElse(null);
        } else {
            preferida = restantes.stream()
                    .filter(Imagen::isPrincipal)
                    .findFirst()
                    .orElse(restantes.isEmpty() ? null : restantes.get(0));
        }
        ensureSinglePrincipal(restantes, preferida);

        imagenRepository.delete(imagen);

        // Si el borrado en Cloudinary falla, la excepción revierte la transacción
        // y la imagen sigue existiendo en la BD (se puede reintentar).
        if (publicId != null && !publicId.isBlank()) {
            imageStorage.delete(publicId);
        }
    }

    /** Reordena las imágenes y opcionalmente marca la principal. */
    public List<ImagenResponse> reorder(Long perfumeId, ImagenOrdenRequest request) {
        findPerfume(perfumeId);
        List<Imagen> imagenes = imagenRepository.findByPerfumeIdOrderByOrdenAsc(perfumeId);
        if (imagenes.isEmpty()) {
            throw new BadRequestException("El perfume no tiene imágenes para reordenar");
        }
        List<Long> ids = request.imagenIds();
        if (ids == null || ids.isEmpty()) {
            throw new BadRequestException("La lista de imágenes no puede estar vacía");
        }
        Set<Long> existentes = imagenes.stream()
                .map(Imagen::getId)
                .collect(Collectors.toSet());
        if (new HashSet<>(ids).size() != ids.size()) {
            throw new BadRequestException("La lista de imágenes contiene ids duplicados");
        }
        if (!existentes.equals(new HashSet<>(ids))) {
            throw new BadRequestException(
                    "La lista de imágenes debe incluir exactamente las imágenes del perfume");
        }
        if (request.principalId() != null && !existentes.contains(request.principalId())) {
            throw new BadRequestException("La imagen principal indicada no pertenece al perfume");
        }

        Map<Long, Imagen> porId = imagenes.stream()
                .collect(Collectors.toMap(Imagen::getId, Function.identity()));
        List<Imagen> ordenadas = ids.stream().map(porId::get).toList();

        Imagen principal;
        if (request.principalId() != null) {
            principal = porId.get(request.principalId());
        } else {
            principal = imagenes.stream()
                    .filter(Imagen::isPrincipal)
                    .findFirst()
                    .orElse(ordenadas.get(0));
        }

        for (int i = 0; i < ordenadas.size(); i++) {
            Imagen imagen = ordenadas.get(i);
            imagen.setOrden(i);
        }
        ensureSinglePrincipal(ordenadas, principal);
        imagenRepository.saveAll(ordenadas);
        return toResponses(ordenadas);
    }

    @Transactional(readOnly = true)
    public List<ImagenResponse> list(Long perfumeId) {
        findPerfume(perfumeId);
        return imagenRepository.findByPerfumeIdOrderByOrdenAsc(perfumeId).stream()
                .map(this::toResponse)
                .toList();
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

    /**
     * Deja exactamente una imagen principal (ninguna si la lista está vacía).
     * Las desmarcaciones se persisten antes de marcar la nueva principal para
     * no violar el índice único parcial idx_imagen_unica_principal.
     */
    private void ensureSinglePrincipal(List<Imagen> imagenes, Imagen preferida) {
        List<Imagen> aDesmarcar = imagenes.stream()
                .filter(i -> i != preferida && i.isPrincipal())
                .toList();
        if (!aDesmarcar.isEmpty()) {
            aDesmarcar.forEach(i -> i.setPrincipal(false));
            imagenRepository.flush();
        }
        if (preferida != null) {
            preferida.setPrincipal(true);
        }
    }

    private List<ImagenResponse> toResponses(List<Imagen> imagenes) {
        return imagenes.stream().map(this::toResponse).toList();
    }

    private ImagenResponse toResponse(Imagen imagen) {
        return new ImagenResponse(imagen.getId(), imagen.getUrl(),
                imagen.getOrden(), imagen.isPrincipal());
    }
}
