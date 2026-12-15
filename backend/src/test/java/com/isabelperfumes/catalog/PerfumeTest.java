package com.isabelperfumes.catalog;

import java.math.BigDecimal;
import java.util.List;

import com.isabelperfumes.common.BadRequestException;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Invariantes del agregado Perfume: colección de imágenes (orden siguiente,
 * una sola principal, máximo 5), stock no negativo, actualización atómica de
 * detalles y etiquetas con "no cambiar" (null).
 */
class PerfumeTest {

    private FamiliaOlfativa familia() {
        FamiliaOlfativa familia = new FamiliaOlfativa("Floral");
        familia.setId(1L);
        return familia;
    }

    private Perfume perfume() {
        return new Perfume("Good Girl", "Carolina Herrera", false, "Ampulosa",
                familia(), Genero.MUJER, 100, Concentracion.EDP,
                new BigDecimal("18500"), new BigDecimal("15900"), 6, true, false,
                "Tuberosa, almizcle");
    }

    /**
     * Perfume con N imágenes (ids 1..N, orden 0..N-1 y la primera como
     * principal). Los ids se asignan a mano porque en unitario no hay Hibernate
     * generándolos.
     */
    private Perfume perfumeConImagenes(int cantidad) {
        Perfume perfume = perfume();
        for (int i = 0; i < cantidad; i++) {
            int nro = i + 1;
            perfume.addImagen(
                    "https://res.cloudinary.com/isabelperfumes/image/upload/v1/gg-" + nro + ".jpg",
                    "gg-" + nro);
            perfume.getImagenes().get(i).setId((long) nro);
        }
        return perfume;
    }

    private List<Long> idsDe(Perfume perfume) {
        return perfume.getImagenes().stream().map(Imagen::getId).toList();
    }

    private List<Integer> ordenesDe(Perfume perfume) {
        return perfume.getImagenes().stream().map(Imagen::getOrden).toList();
    }

    private long principales(Perfume perfume) {
        return perfume.getImagenes().stream().filter(Imagen::isPrincipal).count();
    }

    // ------------------------------------------------------------- addImagen

    @Test
    void addImagenAssignsNextOrderAndFirstImageBecomesPrincipal() {
        Perfume perfume = perfume();

        perfume.addImagen("https://res.cloudinary.com/isabelperfumes/image/upload/v1/gg-1.jpg",
                "gg-1");
        perfume.addImagen("https://res.cloudinary.com/isabelperfumes/image/upload/v1/gg-2.jpg",
                "gg-2");

        assertEquals(List.of(0, 1), ordenesDe(perfume));
        assertEquals(1L, principales(perfume));
        assertTrue(perfume.getImagenes().get(0).isPrincipal());
        assertFalse(perfume.getImagenes().get(1).isPrincipal());
        assertEquals("gg-2", perfume.getImagenes().get(1).getPublicId());
    }

    @Test
    void addImagenWithFiveExistingImagesThrowsAndKeepsFive() {
        Perfume perfume = perfumeConImagenes(5);

        assertThrows(BadRequestException.class,
                () -> perfume.addImagen(
                        "https://res.cloudinary.com/isabelperfumes/image/upload/v1/gg-6.jpg",
                        "gg-6"));

        assertEquals(5, perfume.getImagenes().size());
        assertEquals(List.of(0, 1, 2, 3, 4), ordenesDe(perfume));
        assertEquals(1L, principales(perfume));
    }

    // ---------------------------------------------------------- removeImagen

    @Test
    void removePrincipalImagePromotesLowestOrderRemaining() {
        Perfume perfume = perfumeConImagenes(3);

        perfume.removeImagen(1L);

        assertEquals(List.of(2L, 3L), idsDe(perfume));
        assertEquals(1L, principales(perfume));
        assertTrue(perfume.getImagenes().get(0).isPrincipal());
    }

    @Test
    void removeImageWhenNoPrincipalExistsPromotesLowestOrder() {
        Perfume perfume = perfumeConImagenes(3);
        perfume.getImagenes().forEach(img -> img.setPrincipal(false));

        perfume.removeImagen(3L);

        assertEquals(List.of(1L, 2L), idsDe(perfume));
        assertEquals(1L, principales(perfume));
        assertTrue(perfume.getImagenes().get(0).isPrincipal());
    }

    @Test
    void removeNonPrincipalImageKeepsCurrentPrincipal() {
        Perfume perfume = perfumeConImagenes(3);

        perfume.removeImagen(2L);

        assertEquals(List.of(1L, 3L), idsDe(perfume));
        assertEquals(1L, principales(perfume));
        assertTrue(perfume.getImagenes().get(0).isPrincipal());
    }

    @Test
    void removeLastImageLeavesCollectionEmptyWithoutPrincipal() {
        Perfume perfume = perfumeConImagenes(1);

        perfume.removeImagen(1L);

        assertTrue(perfume.getImagenes().isEmpty());
    }

    @Test
    void removeUnknownImageThrowsBadRequestAndKeepsCollection() {
        Perfume perfume = perfumeConImagenes(2);

        assertThrows(BadRequestException.class, () -> perfume.removeImagen(99L));

        assertEquals(List.of(1L, 2L), idsDe(perfume));
    }

    // --------------------------------------------------------- markPrincipal

    @Test
    void markPrincipalLeavesExactlyOnePrincipal() {
        Perfume perfume = perfumeConImagenes(3);

        perfume.markPrincipal(3L);

        assertEquals(1L, principales(perfume));
        assertFalse(perfume.getImagenes().get(0).isPrincipal());
        assertFalse(perfume.getImagenes().get(1).isPrincipal());
        assertTrue(perfume.getImagenes().get(2).isPrincipal());
    }

    @Test
    void markPrincipalOnUnknownImageThrowsBadRequest() {
        Perfume perfume = perfumeConImagenes(2);

        assertThrows(BadRequestException.class, () -> perfume.markPrincipal(99L));

        assertEquals(1L, principales(perfume));
    }

    // ------------------------------------------------------- reorderImagenes

    @Test
    void reorderAssignsSequentialOrdersFollowingGivenIds() {
        Perfume perfume = perfumeConImagenes(3);

        perfume.reorderImagenes(List.of(3L, 1L, 2L), null);

        assertEquals(List.of(3L, 1L, 2L), idsDe(perfume));
        assertEquals(List.of(0, 1, 2), ordenesDe(perfume));
    }

    @Test
    void reorderWithNullPrincipalIdKeepsExistingPrincipal() {
        Perfume perfume = perfumeConImagenes(3);
        perfume.markPrincipal(2L);

        perfume.reorderImagenes(List.of(3L, 1L, 2L), null);

        assertEquals(List.of(3L, 1L, 2L), idsDe(perfume));
        assertEquals(List.of(0, 1, 2), ordenesDe(perfume));
        assertEquals(1L, principales(perfume));
        assertTrue(perfume.getImagenes().get(2).isPrincipal());
    }

    @Test
    void reorderWithEmptyIdListThrowsBadRequest() {
        Perfume perfume = perfumeConImagenes(2);

        assertThrows(BadRequestException.class,
                () -> perfume.reorderImagenes(List.of(), null));

        assertEquals(List.of(0, 1), ordenesDe(perfume));
    }

    @Test
    void reorderWithDuplicatedIdsThrowsBadRequest() {
        Perfume perfume = perfumeConImagenes(2);

        assertThrows(BadRequestException.class,
                () -> perfume.reorderImagenes(List.of(1L, 1L, 2L), null));

        assertEquals(List.of(1L, 2L), idsDe(perfume));
        assertEquals(List.of(0, 1), ordenesDe(perfume));
    }

    @Test
    void reorderWithForeignIdThrowsBadRequestAndKeepsOrder() {
        Perfume perfume = perfumeConImagenes(2);

        assertThrows(BadRequestException.class,
                () -> perfume.reorderImagenes(List.of(1L, 99L), null));

        assertEquals(List.of(1L, 2L), idsDe(perfume));
        assertEquals(List.of(0, 1), ordenesDe(perfume));
    }

    @Test
    void reorderWithIncompleteIdListThrowsBadRequest() {
        Perfume perfume = perfumeConImagenes(3);

        assertThrows(BadRequestException.class,
                () -> perfume.reorderImagenes(List.of(1L, 2L), null));

        assertEquals(List.of(1L, 2L, 3L), idsDe(perfume));
        assertEquals(List.of(0, 1, 2), ordenesDe(perfume));
    }

    @Test
    void reorderWithForeignPrincipalIdThrowsBadRequest() {
        Perfume perfume = perfumeConImagenes(2);

        assertThrows(BadRequestException.class,
                () -> perfume.reorderImagenes(List.of(1L, 2L), 99L));
    }

    @Test
    void addImagenAfterReorderStillWorks() {
        Perfume perfume = perfumeConImagenes(2);
        perfume.reorderImagenes(List.of(2L, 1L), null);

        perfume.addImagen(
                "https://res.cloudinary.com/isabelperfumes/image/upload/v1/gg-3.jpg", "gg-3");

        assertEquals(3, perfume.getImagenes().size());
        assertEquals(2, perfume.getImagenes().get(2).getOrden());
        assertEquals(1L, principales(perfume));
    }

    // ------------------------------------------------------------ updateStock

    @Test
    void updateStockWithNegativeValueThrowsAndKeepsPreviousStock() {
        Perfume perfume = perfume();

        assertThrows(BadRequestException.class, () -> perfume.updateStock(-1));

        assertEquals(6, perfume.getStock());
    }

    @Test
    void updateStockWithNullValueThrowsAndKeepsPreviousStock() {
        Perfume perfume = perfume();

        assertThrows(BadRequestException.class, () -> perfume.updateStock(null));

        assertEquals(6, perfume.getStock());
    }

    @Test
    void updateStockWithValidValueChangesStock() {
        Perfume perfume = perfume();

        perfume.updateStock(12);

        assertEquals(12, perfume.getStock());
    }

    // ----------------------------------------------------------- updateDetails

    @Test
    void updateDetailsWithInvalidRulesLeavesEntityUntouched() {
        Perfume perfume = perfume();

        // Oferta >= precio: PerfumeRules.validate falla antes de mutar nada
        assertThrows(BadRequestException.class, () -> perfume.updateDetails(
                "Aqua di Giorgio", "Giorgio Armani", true, "Cítrica", familia(), Genero.HOMBRE,
                50, Concentracion.EDT, new BigDecimal("12000"), new BigDecimal("13000"),
                3, false, true, "Bergamota"));

        assertEquals("Good Girl", perfume.getNombre());
        assertEquals("Carolina Herrera", perfume.getMarca());
        assertFalse(perfume.isReplica());
        assertEquals("Ampulosa", perfume.getDescripcion());
        assertEquals(Genero.MUJER, perfume.getGenero());
        assertEquals(100, perfume.getPresentacionMl());
        assertEquals(Concentracion.EDP, perfume.getConcentracion());
        assertEquals(new BigDecimal("18500"), perfume.getPrecio());
        assertEquals(new BigDecimal("15900"), perfume.getPrecioOferta());
        assertEquals(6, perfume.getStock());
        assertTrue(perfume.isDestacado());
        assertFalse(perfume.isNuevo());
        assertEquals("Tuberosa, almizcle", perfume.getPiramideOlfativa());
    }

    @Test
    void updateDetailsWithValidDataAppliesAllFields() {
        Perfume perfume = perfume();
        FamiliaOlfativa nuevaFamilia = new FamiliaOlfativa("Amaderada");
        nuevaFamilia.setId(7L);

        perfume.updateDetails("Aqua di Gio Profondo", "Giorgio Armani", true, "Acuática",
                nuevaFamilia, Genero.HOMBRE, 125, Concentracion.EDT,
                new BigDecimal("22000"), new BigDecimal("18900"), 2, false, true, "Marino");

        assertEquals("Aqua di Gio Profondo", perfume.getNombre());
        assertEquals("Giorgio Armani", perfume.getMarca());
        assertTrue(perfume.isReplica());
        assertEquals("Acuática", perfume.getDescripcion());
        assertEquals(nuevaFamilia, perfume.getFamiliaOlfativa());
        assertEquals(Genero.HOMBRE, perfume.getGenero());
        assertEquals(125, perfume.getPresentacionMl());
        assertEquals(Concentracion.EDT, perfume.getConcentracion());
        assertEquals(new BigDecimal("22000"), perfume.getPrecio());
        assertEquals(new BigDecimal("18900"), perfume.getPrecioOferta());
        assertEquals(2, perfume.getStock());
        assertFalse(perfume.isDestacado());
        assertTrue(perfume.isNuevo());
        assertEquals("Marino", perfume.getPiramideOlfativa());
    }

    // -------------------------------------------------------------- applyTags

    @Test
    void applyTagsWithNullKeepsPreviousValues() {
        Perfume perfume = perfume();

        perfume.applyTags(null, null);

        assertTrue(perfume.isDestacado());
        assertFalse(perfume.isNuevo());
    }

    @Test
    void applyTagsWithFalseTurnsFlagOffAndNullKeepsTheOther() {
        Perfume perfume = perfume();

        perfume.applyTags(false, null);

        assertFalse(perfume.isDestacado());
        assertFalse(perfume.isNuevo());

        perfume.applyTags(null, true);

        assertFalse(perfume.isDestacado());
        assertTrue(perfume.isNuevo());
    }

    // ------------------------------------------------------------- getImagenes

    @Test
    void getImagenesReturnsImmutableListView() {
        Perfume perfume = perfumeConImagenes(2);
        List<Imagen> imagenes = perfume.getImagenes();

        assertThrows(UnsupportedOperationException.class, () -> imagenes.add(new Imagen()));

        assertEquals(2, imagenes.size());
    }
}
