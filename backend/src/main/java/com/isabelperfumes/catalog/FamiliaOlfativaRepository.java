package com.isabelperfumes.catalog;

import org.springframework.data.jpa.repository.JpaRepository;

public interface FamiliaOlfativaRepository extends JpaRepository<FamiliaOlfativa, Long> {

    boolean existsByNombreIgnoreCase(String nombre);

    boolean existsByIdNotAndNombreIgnoreCase(Long id, String nombre);
}
