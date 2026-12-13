package com.isabelperfumes.catalog;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.isabelperfumes.imagen.Imagen;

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

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getMarca() {
        return marca;
    }

    public void setMarca(String marca) {
        this.marca = marca;
    }

    public boolean isReplica() {
        return replica;
    }

    public void setReplica(boolean replica) {
        this.replica = replica;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public FamiliaOlfativa getFamiliaOlfativa() {
        return familiaOlfativa;
    }

    public void setFamiliaOlfativa(FamiliaOlfativa familiaOlfativa) {
        this.familiaOlfativa = familiaOlfativa;
    }

    public Genero getGenero() {
        return genero;
    }

    public void setGenero(Genero genero) {
        this.genero = genero;
    }

    public Integer getPresentacionMl() {
        return presentacionMl;
    }

    public void setPresentacionMl(Integer presentacionMl) {
        this.presentacionMl = presentacionMl;
    }

    public Concentracion getConcentracion() {
        return concentracion;
    }

    public void setConcentracion(Concentracion concentracion) {
        this.concentracion = concentracion;
    }

    public BigDecimal getPrecio() {
        return precio;
    }

    public void setPrecio(BigDecimal precio) {
        this.precio = precio;
    }

    public BigDecimal getPrecioOferta() {
        return precioOferta;
    }

    public void setPrecioOferta(BigDecimal precioOferta) {
        this.precioOferta = precioOferta;
    }

    public Integer getStock() {
        return stock;
    }

    public void setStock(Integer stock) {
        this.stock = stock;
    }

    public boolean isDestacado() {
        return destacado;
    }

    public void setDestacado(boolean destacado) {
        this.destacado = destacado;
    }

    public boolean isNuevo() {
        return nuevo;
    }

    public void setNuevo(boolean nuevo) {
        this.nuevo = nuevo;
    }

    public String getPiramideOlfativa() {
        return piramideOlfativa;
    }

    public void setPiramideOlfativa(String piramideOlfativa) {
        this.piramideOlfativa = piramideOlfativa;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public List<Imagen> getImagenes() {
        return imagenes;
    }

    public void setImagenes(List<Imagen> imagenes) {
        this.imagenes = imagenes;
    }
}
