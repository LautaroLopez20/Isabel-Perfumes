package com.isabelperfumes.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

@SpringBootTest
class PerfumeRepositoryIntegrationTest {

	// Marca exclusiva del test: permite aislar los datos de prueba del catálogo
	// real con el filtro searchPattern (la BD de desarrollo tiene perfumes).
	private static final String MARCA_QA = "QA Stock Filter Brand";
	private static final String SEARCH_PATTERN = "%qa stock filter brand%";

	@Autowired
	PerfumeRepository perfumeRepository;

	@Autowired
	FamiliaOlfativaRepository familiaOlfativaRepository;

	@Autowired
	ImagenRepository imagenRepository;

	private Long perfumeDisponibleId;
	private Long perfumeAgotadoId;
	private FamiliaOlfativa familiaQA;

	@BeforeEach
	void limpiarRestosDeCorridasAnteriores() {
		// Borra perfumes de prueba previos (por si un fallo los dejó en la BD)
		List<Perfume> restos = perfumeRepository.findAllAdminWithFilters(
				SEARCH_PATTERN, null, null, false, false, null, PageRequest.of(0, 100)).getContent();
		perfumeRepository.deleteAll(restos);
	}

	@AfterEach
	void cleanup() {
		// Limpiar perfumes de prueba por ID
		if (perfumeDisponibleId != null) {
			perfumeRepository.deleteById(perfumeDisponibleId);
		}
		if (perfumeAgotadoId != null) {
			perfumeRepository.deleteById(perfumeAgotadoId);
		}
	}

	private FamiliaOlfativa crearFamilia(String nombre) {
		// find-or-create: familia_olfativa_nombre_key es única y la familia
		// puede existir ya (seed o corridas anteriores)
		return familiaOlfativaRepository.findAll().stream()
				.filter(f -> nombre.equals(f.getNombre()))
				.findFirst()
				.orElseGet(() -> familiaOlfativaRepository.save(new FamiliaOlfativa(nombre)));
	}

	@Test
	void stockFilterReturnsCorrectPerfumes() {
		// Arrange: crear un perfume disponible (stock > 0) y uno agotado (stock = 0)
		familiaQA = crearFamilia("Fresca");
		assertNotNull(familiaQA);

		// Constructor: nombre, marca, replica, descripcion, familia, genero, presentacionMl, concentracion, precio, precioOferta, stock, destacado, nuevo, piramide
		Perfume pd = new Perfume("Test QA Available", MARCA_QA, false, null,
				familiaQA, Genero.UNISEX, 100, null,
				new BigDecimal("15000"), null, 10, false, false, null);
		perfumeDisponibleId = perfumeRepository.save(pd).getId();

		Perfume pa = new Perfume("Test QA Agotado", MARCA_QA, false, null,
				familiaQA, Genero.UNISEX, 50, null,
				new BigDecimal("20000"), null, 0, false, false, null);
		perfumeAgotadoId = perfumeRepository.save(pa).getId();

		// Act & Assert: SIN filtro de stock -> deben aparecer ambos
		Page<Perfume> all = perfumeRepository.findAllAdminWithFilters(
				SEARCH_PATTERN, null, null, false, false, null, PageRequest.of(0, 100));
		assertEquals(2, all.getContent().size(),
				"Sin filtro de stock deberían devolverse ambos perfumes (disponible y agotado)");

		// Act & Assert: con DISPONIBLE=true -> solo el de stock > 0
		Page<Perfume> disponibles = perfumeRepository.findAllAdminWithFilters(
				SEARCH_PATTERN, null, null, true, false, null, PageRequest.of(0, 100));
		assertEquals(1, disponibles.getContent().size(),
				"Con filtro DISPONIBLE solo debería devolver el perfume con stock > 0");
		assertEquals("Test QA Available", disponibles.getContent().get(0).getNombre());

		// Act & Assert: con AGOTADO=true -> solo el de stock = 0
		Page<Perfume> agotados = perfumeRepository.findAllAdminWithFilters(
				SEARCH_PATTERN, null, null, false, true, null, PageRequest.of(0, 100));
		assertEquals(1, agotados.getContent().size(),
				"Con filtro AGOTADO solo debería devolver el perfume con stock = 0");
		assertEquals("Test QA Agotado", agotados.getContent().get(0).getNombre());
	}
}
