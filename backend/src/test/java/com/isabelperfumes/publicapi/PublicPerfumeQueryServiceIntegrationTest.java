package com.isabelperfumes.publicapi;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import com.isabelperfumes.AbstractIntegrationTest;
import com.isabelperfumes.catalog.Concentracion;
import com.isabelperfumes.catalog.FamiliaOlfativa;
import com.isabelperfumes.catalog.FamiliaOlfativaRepository;
import com.isabelperfumes.catalog.Genero;
import com.isabelperfumes.catalog.Perfume;
import com.isabelperfumes.catalog.PerfumeRepository;
import com.isabelperfumes.common.PageResponse;
import com.isabelperfumes.publicapi.dto.PublicPerfumeResponse;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Read model público contra PostgreSQL real: el orden del catálogo, los
 * filtros y la paginación los tiene que aplicar SQL (el servicio no ordena
 * en memoria). Estas pruebas no se pueden hacer con mocks: el repositorio
 * devuelve las filas ya ordenadas y paginadas.
 *
 * <p>Los datos se acotan por una marca única por test para que el filtro
 * "marca" delimit el catálogo de prueba.
 */
@Transactional
class PublicPerfumeQueryServiceIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private PublicPerfumeQueryService service;

    @Autowired
    private PerfumeRepository perfumeRepository;

    @Autowired
    private FamiliaOlfativaRepository familiaOlfativaRepository;

    private String marca;
    private Long destacadoId;
    private Long nuevoId;
    private Long comunId;
    private Long agotadoId;

    @BeforeEach
    void createCatalog() {
        marca = "Query QA " + UUID.randomUUID();
        FamiliaOlfativa familia = familiaOlfativaRepository
                .save(new FamiliaOlfativa("Query QA " + UUID.randomUUID()));

        destacadoId = save("Query Noir", 5, true, false, null, familia).getId();
        nuevoId = save("Query Rosa", 5, false, true, null, familia).getId();
        // chk_perfume_precio_oferta: precio_oferta debe ser > 0 y < precio (15000.00).
        comunId = save("Query Citrus", 5, false, false, new BigDecimal("12000.00"), familia).getId();
        agotadoId = save("Query Oud", 0, true, false, null, familia).getId();
    }

    private Perfume save(String nombre, int stock, boolean destacado, boolean nuevo,
            BigDecimal precioOferta, FamiliaOlfativa familia) {
        return perfumeRepository.save(new Perfume(nombre, marca, false, null, familia,
                Genero.UNISEX, 100, Concentracion.EDT, new BigDecimal("15000.00"), precioOferta,
                stock, destacado, nuevo, null));
    }

    private List<Long> ids(PageResponse<PublicPerfumeResponse> result) {
        return result.content().stream().map(PublicPerfumeResponse::id).toList();
    }

    @Test
    void listOrdersAvailableFirstThenDestacadoNuevoAndSoldOutLast() {
        PageResponse<PublicPerfumeResponse> result =
                service.list(null, null, null, marca, null, null, null, 0, 24);

        // Invariante 3: disponibles primero (destacado → nuevo → reciente) y
        // los agotados al final, aunque estén destacados.
        assertEquals(List.of(destacadoId, nuevoId, comunId, agotadoId), ids(result));
        assertEquals(4L, result.totalElements());
    }

    @Test
    void listAppliesSearchStockAndOfferFilters() {
        PageResponse<PublicPerfumeResponse> sinFiltros =
                service.list(null, null, null, marca, null, null, null, 0, 24);
        assertEquals(4, sinFiltros.content().size());

        PageResponse<PublicPerfumeResponse> disponibles =
                service.list(null, null, null, marca, true, null, null, 0, 24);
        assertEquals(List.of(destacadoId, nuevoId, comunId), ids(disponibles));

        PageResponse<PublicPerfumeResponse> enOferta =
                service.list(null, null, null, marca, null, true, null, 0, 24);
        assertEquals(List.of(comunId), ids(enOferta));

        PageResponse<PublicPerfumeResponse> sinCoincidencias =
                service.list("qzx-nada", null, null, marca, null, null, null, 0, 24);
        assertTrue(sinCoincidencias.content().isEmpty());
        assertEquals(0L, sinCoincidencias.totalElements());
    }

    @Test
    void listPaginatesSecondPageAndBeyondEndWithSqlOrder() {
        PageResponse<PublicPerfumeResponse> first =
                service.list(null, null, null, marca, null, null, null, 0, 2);
        PageResponse<PublicPerfumeResponse> second =
                service.list(null, null, null, marca, null, null, null, 1, 2);
        PageResponse<PublicPerfumeResponse> beyondEnd =
                service.list(null, null, null, marca, null, null, null, 2, 2);

        assertEquals(List.of(destacadoId, nuevoId), ids(first));
        assertEquals(List.of(comunId, agotadoId), ids(second));
        assertEquals(4L, first.totalElements());
        assertEquals(2, first.totalPages());
        // page es 0-based (contrato de PageResponse, igual que en el unitario).
        assertEquals(0, first.page());
        assertEquals(2, first.size());

        assertTrue(beyondEnd.content().isEmpty());
        assertEquals(4L, beyondEnd.totalElements());
        assertEquals(2, beyondEnd.totalPages());
        assertEquals(2, beyondEnd.page());
    }

    @Test
    void destacadosReturnsAtMostEightWithStock() {
        FamiliaOlfativa familia = familiaOlfativaRepository
                .save(new FamiliaOlfativa("Query QA " + UUID.randomUUID()));
        for (int i = 0; i < 10; i++) {
            save("Query Destacado " + i, 3, true, false, null, familia);
        }

        List<PublicPerfumeResponse> result = service.destacados(20);

        assertEquals(8, result.size(), "máximo 8 destacados en la home (invariante 8)");
        assertTrue(result.stream().allMatch(PublicPerfumeResponse::disponible),
                "solo destacados con stock > 0");
        assertTrue(result.stream().noneMatch(r -> r.id().equals(agotadoId)),
                "el destacado agotado no debe entrar en los destacados");
        assertEquals(1, service.destacados(0).size(), "el límite se acota a 1 como mínimo");
    }
}
