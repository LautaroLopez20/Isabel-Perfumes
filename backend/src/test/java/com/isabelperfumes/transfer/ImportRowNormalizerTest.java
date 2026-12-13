package com.isabelperfumes.transfer;

import java.util.HashMap;
import java.util.Map;

import com.isabelperfumes.catalog.FamiliaOlfativa;
import com.isabelperfumes.catalog.Genero;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * El normalizador de importación debe aplicar exactamente las mismas reglas
 * numéricas y de campos obligatorios que el CRUD de perfumes, acumulando los
 * errores en la fila en vez de abortar en el primero.
 */
class ImportRowNormalizerTest {

    private static FamiliaOlfativa familia(long id, String nombre) {
        FamiliaOlfativa familia = new FamiliaOlfativa(nombre);
        familia.setId(id);
        return familia;
    }

    private static Map<String, FamiliaOlfativa> familiasCargadas() {
        return Map.of(ImportValues.normalizeFamiliaKey("Cítrica"), familia(1L, "Cítrica"));
    }

    /** Fila válida lista para mutar en cada caso. */
    private static Map<String, String> filaValida() {
        Map<String, String> valores = new HashMap<>();
        valores.put("nombre", "Aqua Di Gió");
        valores.put("marca", "Giorgio Armani");
        valores.put("familia", "Cítrica");
        valores.put("genero", "HOMBRE");
        valores.put("presentacionml", "100");
        valores.put("precio", "$15.000,00");
        valores.put("stock", "5");
        return valores;
    }

    private static NormalizedImportRow normalizar(Map<String, String> valores) {
        return ImportRowNormalizer.normalize(new ImportRawRow(2, valores), familiasCargadas());
    }

    private static void assertUnicoError(Map<String, String> valores, String mensajeEsperado) {
        NormalizedImportRow row = normalizar(valores);

        assertFalse(row.valida(), "La fila debería ser inválida");
        assertEquals(1, row.errores().size(),
                "Solo se esperaba el error de la regla incumplida: " + row.errores());
        assertEquals(mensajeEsperado, row.errores().get(0));
    }

    @Test
    void normalizeReportsAllMissingRequiredFields() {
        NormalizedImportRow row = ImportRowNormalizer.normalize(
                new ImportRawRow(2, Map.of()), Map.of());

        assertFalse(row.valida());
        // nombre, marca, familia, género, presentación, precio y stock.
        assertEquals(7, row.errores().size(), "Errores: " + row.errores());
        assertTrue(row.errores().contains("El nombre es obligatorio"));
        assertTrue(row.errores().contains("La marca es obligatoria"));
        assertTrue(row.errores().contains("La familia olfativa es obligatoria"));
        assertTrue(row.errores().contains("El género es obligatorio"));
        assertTrue(row.errores().contains("La presentación es obligatoria"));
        assertTrue(row.errores().contains("El precio es obligatorio"));
        assertTrue(row.errores().contains("El stock es obligatorio"));
    }

    @Test
    void normalizeAppliesSameNumericRulesAsCrud() {
        Map<String, String> presentacionCero = filaValida();
        presentacionCero.put("presentacionml", "0");
        assertUnicoError(presentacionCero, "La presentación debe ser mayor a 0 ml");

        Map<String, String> presentacionNegativa = filaValida();
        presentacionNegativa.put("presentacionml", "-50");
        assertUnicoError(presentacionNegativa, "La presentación debe ser mayor a 0 ml");

        Map<String, String> precioNegativo = filaValida();
        precioNegativo.put("precio", "-15000");
        assertUnicoError(precioNegativo, "El precio no puede ser negativo");

        Map<String, String> stockNegativo = filaValida();
        stockNegativo.put("stock", "-1");
        assertUnicoError(stockNegativo, "El stock no puede ser negativo");

        Map<String, String> ofertaNegativa = filaValida();
        ofertaNegativa.put("preciooferta", "-500");
        assertUnicoError(ofertaNegativa, "El precio de oferta no puede ser negativo");

        Map<String, String> ofertaIgualAlPrecio = filaValida();
        ofertaIgualAlPrecio.put("preciooferta", "15000");
        assertUnicoError(ofertaIgualAlPrecio, "El precio de oferta debe ser menor al precio");

        Map<String, String> ofertaMayorAlPrecio = filaValida();
        ofertaMayorAlPrecio.put("preciooferta", "18000");
        assertUnicoError(ofertaMayorAlPrecio, "El precio de oferta debe ser menor al precio");

        // Control: la misma fila sin mutaciones no acumula errores.
        NormalizedImportRow valida = normalizar(filaValida());
        assertTrue(valida.valida(), "Errores inesperados: " + valida.errores());
        assertEquals(Genero.HOMBRE, valida.genero());
        assertEquals(1L, valida.familia().getId());
    }

    @Test
    void optionalTextBecomesNullAndBooleansDefaultFalse() {
        Map<String, String> valores = filaValida();
        valores.put("descripcion", "   ");
        valores.put("piramideolfativa", "");

        NormalizedImportRow row = normalizar(valores);

        assertTrue(row.valida(), "Errores inesperados: " + row.errores());
        assertNull(row.descripcion());
        assertNull(row.piramideOlfativa());
        assertFalse(row.replica());
        assertFalse(row.destacado());
        assertFalse(row.nuevo());
    }
}
