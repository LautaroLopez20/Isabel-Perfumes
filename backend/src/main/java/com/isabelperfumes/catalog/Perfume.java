package com.isabelperfumes.catalog;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Set;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import com.isabelperfumes.common.BadRequestException;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
public class Perfume {

    static final int MAX_IMAGENES = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "nombre", nullable = false)
    private String nombre;

    @Column(name = "marca", nullable = false)
    private String marca;

    @Column(name = "replica", nullable = false)
    private boolean replica;

    @Column(name = "descripcion")
    private String descripcion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "familia_olfativa_id", nullable = false)
    private FamiliaOlfativa familiaOlfativa;

    @Enumerated(EnumType.STRING)
    @Column(name = "genero", nullable = false)
    private Genero genero;

    @Column(name = "presentacion_ml", nullable = false)
    private Integer presentacionMl;

    @Enumerated(EnumType.STRING)
    @Column(name = "concentracion")
    private Concentracion concentracion;

    @Column(name = "precio", nullable = false, precision = 12, scale = 2)
    private BigDecimal precio;

    @Column(name = "precio_oferta", precision = 12, scale = 2)
    private BigDecimal precioOferta;

    @Column(name = "stock", nullable = false)
    private Integer stock;

    @Column(name = "destacado", nullable = false)
    private boolean destacado;

    @Column(name = "nuevo", nullable = false)
    private boolean nuevo;

    @Column(name = "piramide_olfativa")
    private String piramideOlfativa;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "perfume", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orden")
    private List<Imagen> imagenes = new ArrayList<>();

    public Perfume() {
    }

    public Perfume(String nombre, String marca, boolean replica, String descripcion,
            FamiliaOlfativa familiaOlfativa, Genero genero, Integer presentacionMl,
            Concentracion concentracion, BigDecimal precio, BigDecimal precioOferta,
            Integer stock, boolean destacado, boolean nuevo, String piramideOlfativa) {
        this.nombre = nombre;
        this.marca = marca;
        this.replica = replica;
        this.descripcion = descripcion;
        this.familiaOlfativa = familiaOlfativa;
        this.genero = genero;
        this.presentacionMl = presentacionMl;
        this.concentracion = concentracion;
        this.precio = precio;
        this.precioOferta = precioOferta;
        this.stock = stock;
        this.destacado = destacado;
        this.nuevo = nuevo;
        this.piramideOlfativa = piramideOlfativa;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNombre() {
        return nombre;
    }

    public String getMarca() {
        return marca;
    }

    public boolean isReplica() {
        return replica;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public FamiliaOlfativa getFamiliaOlfativa() {
        return familiaOlfativa;
    }

    public Genero getGenero() {
        return genero;
    }

    public Integer getPresentacionMl() {
        return presentacionMl;
    }

    public Concentracion getConcentracion() {
        return concentracion;
    }

    public BigDecimal getPrecio() {
        return precio;
    }

    public BigDecimal getPrecioOferta() {
        return precioOferta;
    }

    public Integer getStock() {
        return stock;
    }

    public void updateStock(Integer stock) {
        if (stock == null || stock < 0) {
            throw new BadRequestException("El stock no puede ser negativo");
        }
        this.stock = stock;
    }

    public boolean isDestacado() {
        return destacado;
    }

    public boolean isNuevo() {
        return nuevo;
    }

    public String getPiramideOlfativa() {
        return piramideOlfativa;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    /**
     * Actualiza todos los campos editables del formulario. Valida con
     * {@link PerfumeRules validate()} antes de mutar; si hay errores, nada cambia.
     */
    public void updateDetails(String nombre, String marca, boolean replica, String descripcion,
            FamiliaOlfativa familiaOlfativa, Genero genero, Integer presentacionMl,
            Concentracion concentracion, BigDecimal precio, BigDecimal precioOferta,
            Integer stock, boolean destacado, boolean nuevo, String piramideOlfativa) {
        PerfumeRules.validate(precio, precioOferta, stock, presentacionMl);
        this.nombre = nombre;
        this.marca = marca;
        this.replica = replica;
        this.descripcion = descripcion;
        this.familiaOlfativa = familiaOlfativa;
        this.genero = genero;
        this.presentacionMl = presentacionMl;
        this.concentracion = concentracion;
        this.precio = precio;
        this.precioOferta = precioOferta;
        this.stock = stock;
        this.destacado = destacado;
        this.nuevo = nuevo;
        this.piramideOlfativa = piramideOlfativa;
    }

    /**
     * Aplica etiquetas (destacado/nuevo) solo si no son null.
     * {@code null} significa "no cambiar".
     */
    public void applyTags(Boolean destacado, Boolean nuevo) {
        if (destacado != null) {
            this.destacado = destacado;
        }
        if (nuevo != null) {
            this.nuevo = nuevo;
        }
    }

    /**
     * Aplica todos los campos de una fila de importación de forma atómica.
     * Utiliza {@link # updateDetails} para validación y mutación consistentes.
     */
    public void updateFromImport(String nombre, String marca, boolean replica, String descripcion,
            FamiliaOlfativa familiaOlfativa, Genero genero, Integer presentacionMl,
            Concentracion concentracion, BigDecimal precio, BigDecimal precioOferta,
            Integer stock, boolean destacado, boolean nuevo,
            String piramideOlfativa) {
        updateDetails(nombre, marca, replica, descripcion, familiaOlfativa, genero, presentacionMl,
                concentracion, precio, precioOferta, stock, destacado, nuevo, piramideOlfativa);
    }

    /**
     * Devuelve una vista no modificable de las imágenes del perfume.
     */
    public List<Imagen> getImagenes() {
        return Collections.unmodifiableList(imagenes);
    }

    /**
     * Agrega una nueva imagen al perfume.
     * - Si el perfume no tiene imágenes, la nueva pasa a ser la principal (orden 0).
     * - Si ya hay imágenes, la nueva obtiene el siguiente orden (máximo actual + 1)
     *   y no es principal (se conserva la principal existente).
     * - Lanza BadRequestException si ya hay 5 imágenes.
     */
    public void addImagen(String url, String publicId) {
        if (imagenes.size() >= MAX_IMAGENES) {
            throw new BadRequestException("No se pueden agregar más de 5 imágenes por perfume");
        }
        Integer nextOrder;
        if (imagenes.isEmpty()) {
            nextOrder = 0;
        } else {
            nextOrder = imagenes.stream()
                    .mapToInt(Imagen::getOrden)
                    .max()
                    .getAsInt() + 1;
        }
        boolean esPrincipal = imagenes.isEmpty();
        Imagen nueva = new Imagen(this, url, publicId, nextOrder, esPrincipal);
        imagenes.add(nueva);
    }

    /**
     * Elimina una imagen por su ID.
     * Si la imagen eliminada era principal y quedan otras imágenes,
     * promociona la de menor orden como principal.
     * Si la imagen no pertenece a este perfume, lanza BadRequestException.
     */
    public void removeImagen(Long imagenId) {
        Imagen aRemover = null;
        for (Imagen img : imagenes) {
            if (img.getId().equals(imagenId)) {
                aRemover = img;
                break;
            }
        }
        if (aRemover == null) {
            throw new BadRequestException("Imagen no encontrada en este perfume");
        }
        
        boolean eraPrincipal = aRemover.isPrincipal();
        imagenes.remove(aRemover);
        
        // Invariante: con imágenes, exactamente una principal
        if (imagenes.isEmpty()) {
            // No images left, no principal needed
            return;
        }
        
        boolean hayPrincipal = imagenes.stream().anyMatch(Imagen::isPrincipal);
        
        if (eraPrincipal || !hayPrincipal) {
            // Need to establish a principal:
            // - If removed image was principal, promote lowest-order remaining
            // - If removed image was not principal and no current principal exists, promote lowest-order
            Imagen nuevaPrincipal = imagenes.stream()
                    .min(java.util.Comparator.comparingInt(Imagen::getOrden))
                    .orElseThrow();
            nuevaPrincipal.setPrincipal(true);
        }
        // If removed was not principal and there's already a principal, invariant already maintained
    }

    /**
     * Marca una imagen específica como principal.
     * Desmarca cualquier otra imagen que fuera principal.
     * Lanza BadRequestException si la imagen no pertenece a este perfume.
     */
    public void markPrincipal(Long imagenId) {
        Imagen aMarcar = null;
        for (Imagen img : imagenes) {
            if (img.getId().equals(imagenId)) {
                aMarcar = img;
                break;
            }
        }
        if (aMarcar == null) {
            throw new BadRequestException("Imagen no encontrada en este perfume");
        }
        
        // Desmarcar todas las demás
        imagenes.stream()
                .filter(img -> !img.getId().equals(imagenId))
                .forEach(img -> img.setPrincipal(false));
        aMarcar.setPrincipal(true);
    }

    /**
     * Reordena las imágenes según la lista de IDs proporcionada y opcionalmente
     * establece la imagen principal.
     * - ids: lista de IDs de imágenes en el nuevo orden deseado.
     * - principalId: ID de la imagen a marcar como principal (puede ser null).
     * Lanza BadRequestException si algún ID no pertenece a este perfume
     * o si la lista está vacía o contiene duplicados.
     */
    public void reorderImagenes(List<Long> ids, Long principalId) {
        if (ids == null || ids.isEmpty()) {
            throw new BadRequestException("La lista de IDs de imágenes no puede estar vacía");
        }
        Set<Long> idsSet = new java.util.HashSet<>(ids);
        if (idsSet.size() != ids.size()) {
            throw new BadRequestException("La lista de IDs contiene duplicados");
        }
        
        // Verificar que todos los IDs pertenezcan a este perfume
        for (Long id : ids) {
            if (!imagenes.stream().anyMatch(img -> img.getId().equals(id))) {
                throw new BadRequestException("El ID " + id + " no pertenece a este perfume");
            }
        }
        
        // Validar que la lista cubre TODAS las imágenes (misma cantidad, sin duplicados)
        if (ids.size() != imagenes.size()) {
            throw new BadRequestException("La lista de IDs debe cubrir todas las imágenes del perfume");
        }
        
        // Reordenar: crear mapeo de ID -> nueva posición
        java.util.Map<Long, Integer> idAIndice = new java.util.HashMap<>();
        for (int i = 0; i < ids.size(); i++) {
            idAIndice.put(ids.get(i), i);
        }
        
        // Ordenar las imágenes actuales por el nuevo orden
        List<Imagen> ordenadas = imagenes.stream()
                .sorted((a, b) -> idAIndice.get(a.getId()).compareTo(idAIndice.get(b.getId())))
                .toList();
        
        // Asignar nuevos órdenes (0, 1, 2, ...)
        for (int i = 0; i < ordenadas.size(); i++) {
            ordenadas.get(i).setOrden(i);
        }
        
        // Manejar la imagen principal
        if (principalId != null) {
            boolean encontrado = false;
            for (Imagen img : ordenadas) {
                if (img.getId().equals(principalId)) {
                    // Desmarcar todas las demás
                    ordenadas.stream()
                            .filter(i -> !i.getId().equals(principalId))
                            .forEach(i -> i.setPrincipal(false));
                    img.setPrincipal(true);
                    encontrado = true;
                    break;
                }
            }
            if (!encontrado) {
                throw new BadRequestException("La imagen principal indicada no pertenece a este perfume");
            }
        } else {
            // Sin especificar main: conservar la principal existente si hay,
            // Otherwise promover la primera imagen
            Imagen existingPrincipal = ordenadas.stream()
                    .filter(Imagen::isPrincipal)
                    .findFirst()
                    .orElse(null);
            if (existingPrincipal != null) {
                // Conservar la principal existente, desmarcar las demás
                ordenadas.stream()
                        .filter(img -> !img.equals(existingPrincipal))
                        .forEach(img -> img.setPrincipal(false));
            } else {
                // No hay principal, promover la primera
                ordenadas.get(0).setPrincipal(true);
            }
        }
        
        // Reemplazar la colección interna con las imágenes reordenadas
        this.imagenes = new ArrayList<>(ordenadas);
    }
}