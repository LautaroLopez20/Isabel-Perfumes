package com.isabelperfumes.catalog;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ImagenRepository extends JpaRepository<Imagen, Long> {

    /** Ids de perfumes que tienen al menos una imagen. */
    @Query("select distinct i.perfume.id from Imagen i where i.perfume.id in :perfumeIds")
    List<Long> findPerfumeIdsWithImagen(@Param("perfumeIds") List<Long> perfumeIds);

    /** Imágenes de un perfume ordenadas por su posición en la galería. */
    List<Imagen> findByPerfumeIdOrderByOrdenAsc(Long perfumeId);

    /** Imágenes de varios perfumes en una sola consulta, ordenadas por galería. */
    @Query("select i from Imagen i where i.perfume.id in :perfumeIds"
            + " order by i.orden asc, i.id asc")
    List<Imagen> findByPerfumeIds(@Param("perfumeIds") List<Long> perfumeIds);
}