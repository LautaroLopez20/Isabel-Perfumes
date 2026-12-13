package com.isabelperfumes.catalog;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import com.isabelperfumes.AbstractIntegrationTest;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
