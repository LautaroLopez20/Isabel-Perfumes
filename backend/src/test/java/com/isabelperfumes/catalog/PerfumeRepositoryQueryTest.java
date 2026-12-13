package com.isabelperfumes.catalog;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import com.isabelperfumes.AbstractIntegrationTest;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifica contra PostgreSQL real que los filtros booleanos de la query
 * pública devuelven lo mismo que la cuenta. Los métodos del repositorio
 * reciben {@code boolean} primitivo, así que el caso "filtro ausente/null"
 * llega como {@code false} (es lo que hace {@code PublicPerfumeService}).
 */
@Transactional
class PerfumeRepositoryQueryTest extends AbstractIntegrationTest {

    @Autowired
    private PerfumeRepository perfumeRepository;

    @Autowired
    private FamiliaOlfativaRepository familiaOlfativaRepository;

    @Test
    void publicFiltersAndCountAreCoherent() {
        String marca = "Marca QA " + UUID.randomUUID();
        String marcaLower = marca.toLowerCase();
        FamiliaOlfativa familia = familiaOlfativaRepository
                .save(new FamiliaOlfativa("QA Floral " + UUID.randomUUID()));

        perfumeRepository.saveAll(List.of(
                // Disponible, en oferta y réplica.
                new Perfume("Noir Absolu QA", marca, true, null, familia, Genero.HOMBRE, 100,
                        Concentracion.EDP, new BigDecimal("150000.00"), new BigDecimal("120000.00"),
                        5, true, true, null),
                // Agotado, sin oferta y original.
                new Perfume("Rosa Imperial QA", marca, false, null, familia, Genero.MUJER, 50,
                        Concentracion.EDT, new BigDecimal("90000.00"), null,
                        0, false, false, null),
                // Disponible, sin oferta y original.
                new Perfume("Citrus Vibes QA", marca, false, null, familia, Genero.UNISEX, 100,
                        Concentracion.EDT, new BigDecimal("75000.00"), null,
                        12, false, true, null),
                // Agotado, en oferta y réplica.
                new Perfume("Oud Reserve QA", marca, true, null, familia, Genero.UNISEX, 50,
                        Concentracion.PARFUM, new BigDecimal("210000.00"), new BigDecimal("180000.00"),
                        0, true, false, null)));
        perfumeRepository.flush();

        // Sin filtros activos: todo el catálogo de prueba.
        assertCoherent(null, null, null, marcaLower, false, false, false, 4);
        // Solo disponibles / solo oferta / solo réplica.
        assertCoherent(null, null, null, marcaLower, true, false, false, 2);
        assertCoherent(null, null, null, marcaLower, false, true, false, 2);
        assertCoherent(null, null, null, marcaLower, false, false, true, 2);
        // Combinaciones de booleanos.
        assertCoherent(null, null, null, marcaLower, true, true, false, 1);
        assertCoherent(null, null, null, marcaLower, true, false, true, 1);
        assertCoherent(null, null, null, marcaLower, false, true, true, 2);
        assertCoherent(null, null, null, marcaLower, true, true, true, 1);
        // Filtros adicionales junto a los booleanos.
        assertCoherent(null, familia.getId(), null, marcaLower, false, false, false, 4);
        assertCoherent(null, null, Genero.UNISEX, marcaLower, false, false, false, 2);
        assertCoherent(null, null, Genero.MUJER, marcaLower, true, false, false, 0);
        assertCoherent("%noir%", null, null, marcaLower, false, false, false, 1);
    }

    @Test
    void aggregatesAndDistinctsMatchRealSql() {
        // Tabla vacía: los agregados no deben inventar valores.
        perfumeRepository.deleteAll();
        perfumeRepository.flush();

        assertNull(perfumeRepository.sumStock(),
                "sumStock debe ser null cuando la tabla está vacía");
        assertEquals(0L, perfumeRepository.countByStock(0),
                "countByStock(0) debe ser 0 sin perfumes");
        assertTrue(perfumeRepository.findMarcasDistinct().isEmpty(),
                "findMarcasDistinct debe devolver una lista vacía sin perfumes");

        FamiliaOlfativa familia = familiaOlfativaRepository
                .save(new FamiliaOlfativa("QA Amaderada " + UUID.randomUUID()));

        Perfume noirAbsolu = new Perfume("Noir Absolu QA", "Lattafa QA", false, null, familia,
                Genero.HOMBRE, 100, Concentracion.EDP, new BigDecimal("150000.00"), null,
                3, true, true, null);
        Perfume rosaImperial = new Perfume("Rosa Imperial QA", "lattafa qa", false, null, familia,
                Genero.MUJER, 50, Concentracion.EDT, new BigDecimal("90000.00"), null,
                7, true, false, null);
        Perfume citrusVibes = new Perfume("Citrus Vibes QA", "Dior QA", false, null, familia,
                Genero.UNISEX, 100, Concentracion.EDT, new BigDecimal("75000.00"), null,
                0, false, true, null);
        Perfume oudReserve = new Perfume("Oud Reserve QA", "Dior QA", false, null, familia,
                Genero.UNISEX, 50, Concentracion.PARFUM, new BigDecimal("210000.00"),
                new BigDecimal("180000.00"), 0, true, false, null);
        perfumeRepository.saveAll(List.of(noirAbsolu, rosaImperial, citrusVibes, oudReserve));
        perfumeRepository.flush();

        Long totalUnidades = perfumeRepository.sumStock();
        assertNotNull(totalUnidades, "sumStock debe devolver la suma cuando hay filas");
        assertEquals(10L, totalUnidades.longValue(),
                "sumStock debe sumar el stock de todas las presentaciones (3 + 7 + 0 + 0)");

        assertEquals(2L, perfumeRepository.countByStock(0),
                "countByStock(0) debe contar las dos presentaciones agotadas");

        List<String> marcas = perfumeRepository.findMarcasDistinct();
        assertTrue(marcas.stream().noneMatch(marca -> marca == null || marca.isBlank()),
                "findMarcasDistinct no debe devolver marcas nulas o en blanco: " + marcas);
        assertEquals(3, marcas.size(),
                "SQL DISTINCT distingue mayúsculas, se esperan 3 marcas: " + marcas);
        assertTrue(marcas.contains("Lattafa QA"), "Falta la marca 'Lattafa QA': " + marcas);
        assertTrue(marcas.contains("lattafa qa"),
                "La marca en minúsculas es otra fila para SQL DISTINCT: " + marcas);
        assertTrue(marcas.contains("Dior QA"), "Falta la marca 'Dior QA': " + marcas);

        List<Perfume> destacadosDisponibles =
                perfumeRepository.findByDestacadoTrueAndStockGreaterThan(0);
        assertEquals(2, destacadosDisponibles.size(),
                "Solo deben salir los destacados con stock > 0");
        assertTrue(destacadosDisponibles.stream()
                        .allMatch(perfume -> perfume.isDestacado() && perfume.getStock() > 0),
                "Todos los resultados deben ser destacados y estar disponibles");
        assertTrue(destacadosDisponibles.stream()
                        .anyMatch(perfume -> perfume.getId().equals(noirAbsolu.getId())),
                "Noir Absolu QA (destacado, stock 3) debe estar en el resultado");
        assertTrue(destacadosDisponibles.stream()
                        .anyMatch(perfume -> perfume.getId().equals(rosaImperial.getId())),
                "Rosa Imperial QA (destacado, stock 7) debe estar en el resultado");
        assertFalse(destacadosDisponibles.stream()
                        .anyMatch(perfume -> perfume.getId().equals(oudReserve.getId())),
                "Oud Reserve QA está destacado pero agotado: no debe estar en el resultado");

        List<Perfume> sameProduct =
                perfumeRepository.findSameProduct("NOIR ABSOLU qa", "LATTAFA qa", 100);
        assertEquals(1, sameProduct.size(),
                "findSameProduct debe encontrar el producto ignorando mayúsculas");
        assertEquals(noirAbsolu.getId(), sameProduct.get(0).getId(),
                "El id encontrado debe ser el del perfume real");
        assertTrue(perfumeRepository.findSameProduct("Noir Absolu QA", "Lattafa QA", 50).isEmpty(),
                "Una presentación de 50 ml no es el mismo producto que 100 ml");
        assertTrue(perfumeRepository.findSameProduct("Rosa Imperial QA", "Lattafa QA", 100).isEmpty(),
                "Un nombre distinto no es el mismo producto");
    }

    private void assertCoherent(String searchPattern, Long familiaId, Genero genero, String marcaLower,
            boolean disponibleOn, boolean ofertaOn, boolean replicaOn, int expected) {
        List<Perfume> content = perfumeRepository.searchPublic(searchPattern, familiaId, genero, marcaLower,
                disponibleOn, ofertaOn, replicaOn);
        long count = perfumeRepository.countPublic(searchPattern, familiaId, genero, marcaLower,
                disponibleOn, ofertaOn, replicaOn);

        assertEquals(expected, count,
                "countPublic no coincide con lo esperado para disponible=" + disponibleOn
                        + ", oferta=" + ofertaOn + ", replica=" + replicaOn);
        assertEquals(content.size(), count,
                "searchPublic devolvió " + content.size() + " filas pero countPublic contó " + count);
    }
}
