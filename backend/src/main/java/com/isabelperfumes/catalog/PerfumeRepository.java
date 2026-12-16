package com.isabelperfumes.catalog;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PerfumeRepository extends JpaRepository<Perfume, Long>,
        JpaSpecificationExecutor<Perfume> {

    List<Perfume> findByStockGreaterThanOrderByDestacadoDescNuevoDescCreatedAtDesc(Integer stock);

    boolean existsByFamiliaOlfativa_Id(Long familiaId);

    long countByStock(Integer stock);

    @Query("select sum(p.stock) from Perfume p")
    Long sumStock();

    /**
     * Cuenta perfumes con el mismo producto (nombre + marca + presentación),
     * ignorando el perfume con id excludedId (usar -1 al crear).
     */
    @Query("select count(p) from Perfume p"
            + " where lower(p.nombre) = lower(:nombre)"
            + " and lower(p.marca) = lower(:marca)"
            + " and p.presentacionMl = :presentacionMl"
            + " and p.id <> :excludedId")
    long countSameProduct(@Param("nombre") String nombre,
                          @Param("marca") String marca,
                          @Param("presentacionMl") Integer presentacionMl,
                          @Param("excludedId") Long excludedId);

    /**
     * Perfumes que coinciden con la clave natural (nombre + marca +
     * presentación), sin distinguir mayúsculas. Lo usa la importación para
     * resolver el upsert y detectar ambigüedades.
     */
    @Query("select p from Perfume p"
            + " where lower(p.nombre) = lower(:nombre)"
            + " and lower(p.marca) = lower(:marca)"
            + " and p.presentacionMl = :presentacionMl")
    List<Perfume> findSameProduct(@Param("nombre") String nombre,
                                  @Param("marca") String marca,
                                  @Param("presentacionMl") Integer presentacionMl);

    /**
     * Perfumes del catálogo público que cumplen todos los filtros, sin paginar
     * ni ordenar: el orden obligatorio (disponibles primero y, dentro de cada
     * grupo, destacados → nuevos → recientes) lo aplica el servicio con un
     * comparador único, igual que para la paginación.
     *
     * <p>Los tres booleanos viajan siempre en valor (nunca null): cuando están
     * en false el filtro no se aplica.
     */
    @Query("""
            select p from Perfume p
            where (:searchPattern is null
                   or lower(p.nombre) like :searchPattern
                   or lower(p.marca) like :searchPattern)
              and (:familiaId is null or p.familiaOlfativa.id = :familiaId)
              and (:genero is null or p.genero = :genero)
              and (:marcaLower is null or lower(p.marca) = :marcaLower)
              and (:disponibleOn = false or p.stock > 0)
              and (:ofertaOn = false or p.precioOferta is not null)
              and (:replicaOn = false or p.replica = true)
            """)
    List<Perfume> searchPublic(@Param("searchPattern") String searchPattern,
                               @Param("familiaId") Long familiaId,
                               @Param("genero") Genero genero,
                               @Param("marcaLower") String marcaLower,
                               @Param("disponibleOn") boolean disponibleOn,
                               @Param("ofertaOn") boolean ofertaOn,
                               @Param("replicaOn") boolean replicaOn);

    /** Cuenta de perfumes que cumplen los mismos filtros públicos. */
    @Query("""
            select count(p) from Perfume p
            where (:searchPattern is null
                   or lower(p.nombre) like :searchPattern
                   or lower(p.marca) like :searchPattern)
              and (:familiaId is null or p.familiaOlfativa.id = :familiaId)
              and (:genero is null or p.genero = :genero)
              and (:marcaLower is null or lower(p.marca) = :marcaLower)
              and (:disponibleOn = false or p.stock > 0)
              and (:ofertaOn = false or p.precioOferta is not null)
              and (:replicaOn = false or p.replica = true)
            """)
    long countPublic(@Param("searchPattern") String searchPattern,
                     @Param("familiaId") Long familiaId,
                     @Param("genero") Genero genero,
                     @Param("marcaLower") String marcaLower,
                     @Param("disponibleOn") boolean disponibleOn,
                     @Param("ofertaOn") boolean ofertaOn,
                     @Param("replicaOn") boolean replicaOn);

    /** Destacados con stock disponible, para la home (máximo 8 los sirve el servicio). */
    List<Perfume> findByDestacadoTrueAndStockGreaterThan(Integer stock);

    /**
     * Listado admin paginado con filtros en SQL.
     * Filtros: search (nombre/marca), familiaId, genero, stock (disponible/agotado), conFoto.
     * Orden en SQL: createdAt desc, id desc como desempate.
     * Filtro conFoto usa EXISTS en SQL, no filtrado en memoria.
     */
    @Query(value = """
        select p from Perfume p
        where (:searchPattern is null
               or lower(p.nombre) like :searchPattern
               or lower(p.marca) like :searchPattern)
          and (:familiaId is null or p.familiaOlfativa.id = :familiaId)
          and (:genero is null or p.genero = :genero)
          and (:stockDisponible = false or p.stock > 0)
          and (:stockAgotado = false or p.stock = 0)
          and (:conFoto is null or exists (select 1 from Imagen i where i.perfume = p))
        order by p.createdAt desc, p.id desc
        """,
        countQuery = """
        select count(p) from Perfume p
        where (:searchPattern is null
               or lower(p.nombre) like :searchPattern
               or lower(p.marca) like :searchPattern)
           and (:familiaId is null or p.familiaOlfativa.id = :familiaId)
           and (:genero is null or p.genero = :genero)
           and (:stockDisponible = false or p.stock > 0)
           and (:stockAgotado = false or p.stock = 0)
           and (:conFoto is null or exists (select 1 from Imagen i where i.perfume = p))
        """
    )
    Page<Perfume> findAllAdminWithFilters(
        @Param("searchPattern") String searchPattern,
        @Param("familiaId") Long familiaId,
        @Param("genero") Genero genero,
        @Param("stockDisponible") boolean stockDisponible,
        @Param("stockAgotado") boolean stockAgotado,
        @Param("conFoto") Boolean conFoto,
        Pageable pageable);

    /** Marcas distintas del catálogo; el orden alfabético lo aplica el servicio. */
    @Query("select distinct p.marca from Perfume p")
    List<String> findMarcasDistinct();

    @Query(value = """
            select p from Perfume p
            where (:searchPattern is null
                   or lower(p.nombre) like :searchPattern
                   or lower(p.marca) like :searchPattern)
              and (:familiaId is null or p.familiaOlfativa.id = :familiaId)
              and (:genero is null or p.genero = :genero)
              and (:marcaLower is null or lower(p.marca) = :marcaLower)
              and (:disponibleOn = false or p.stock > 0)
              and (:ofertaOn = false or p.precioOferta is not null)
              and (:replicaOn = false or p.replica = true)
            order by case when p.stock > 0 then 0 else 1 end,
                     p.destacado desc, p.nuevo desc, p.createdAt desc, p.id desc
            """,
            countQuery = """
            select count(p) from Perfume p
            where (:searchPattern is null
                   or lower(p.nombre) like :searchPattern
                   or lower(p.marca) like :searchPattern)
              and (:familiaId is null or p.familiaOlfativa.id = :familiaId)
              and (:genero is null or p.genero = :genero)
              and (:marcaLower is null or lower(p.marca) = :marcaLower)
              and (:disponibleOn = false or p.stock > 0)
              and (:ofertaOn = false or p.precioOferta is not null)
              and (:replicaOn = false or p.replica = true)
            """)
    Page<Perfume> findPublicWithOrder(
        @Param("searchPattern") String searchPattern,
        @Param("familiaId") Long familiaId,
        @Param("genero") Genero genero,
        @Param("marcaLower") String marcaLower,
        @Param("disponibleOn") boolean disponibleOn,
        @Param("ofertaOn") boolean ofertaOn,
        @Param("replicaOn") boolean replicaOn,
        Pageable pageable);
}
