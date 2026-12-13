package com.isabelperfumes.transfer;

import java.math.BigDecimal;

import com.isabelperfumes.catalog.Concentracion;
import com.isabelperfumes.catalog.Genero;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImportValuesTest {

    // --- Precios (es-AR / plano / con $) ---

    @Test
    void priceEsArWithSymbolAndDecimals() {
        assertEquals(new BigDecimal("15000.50"),
                ImportValues.parsePrice("$15.000,50"));
    }

    @Test
    void priceThousandsDotOnly() {
        assertEquals(new BigDecimal("15000.00"), ImportValues.parsePrice("15.000"));
        assertEquals(new BigDecimal("100000.00"), ImportValues.parsePrice("100.000"));
        // Un dígito entero y $ opcional: también es separador de miles.
        assertEquals(new BigDecimal("8000.00"), ImportValues.parsePrice("$ 8.000"));
        assertEquals(new BigDecimal("1000.00"), ImportValues.parsePrice("1.000"));
        assertEquals(new BigDecimal("999999.00"), ImportValues.parsePrice("999.999"));
    }

    @Test
    void priceDotWithThreeFractionDigitsButLongIntegerPartIsDecimal() {
        // La parte entera tiene 4 dígitos: no puede ser de miles, es decimal.
        assertEquals(new BigDecimal("1234.57"), ImportValues.parsePrice("1234.567"));
        // Dos dígitos de fracción: decimal real.
        assertEquals(new BigDecimal("15.00"), ImportValues.parsePrice("15.00"));
    }

    @Test
    void pricePlainDotDecimal() {
        assertEquals(new BigDecimal("15000.50"), ImportValues.parsePrice("15000.50"));
        assertEquals(new BigDecimal("15000.00"), ImportValues.parsePrice("15000"));
    }

    @Test
    void priceCommaDecimalEsAr() {
        assertEquals(new BigDecimal("15000.50"), ImportValues.parsePrice("15000,50"));
        // En es-AR la coma es decimal: "15,000" son 15,00 (no 15.000).
        assertEquals(new BigDecimal("15.00"), ImportValues.parsePrice("15,000"));
    }

    @Test
    void priceUsStyleWithBothSeparators() {
        assertEquals(new BigDecimal("15000.50"), ImportValues.parsePrice("15,000.50"));
    }

    @Test
    void priceMultipleDotsAreThousands() {
        assertEquals(new BigDecimal("1234567.00"), ImportValues.parsePrice("1.234.567"));
    }

    @Test
    void priceNegativeAndScaleTwo() {
        assertEquals(new BigDecimal("-5000.00"), ImportValues.parsePrice("-5000"));
        assertEquals(2, ImportValues.parsePrice("10").scale());
    }

    @Test
    void priceInvalidThrows() {
        assertThrows(InvalidFieldValueException.class, () -> ImportValues.parsePrice("abc"));
        assertThrows(InvalidFieldValueException.class, () -> ImportValues.parsePrice(""));
    }

    // --- Booleanos tolerantes ---

    @Test
    void booleanTolerantVariants() {
        assertTrue(ImportValues.parseBoolean("true", "replica"));
        assertTrue(ImportValues.parseBoolean("SÍ", "replica"));
        assertTrue(ImportValues.parseBoolean("si", "replica"));
        assertTrue(ImportValues.parseBoolean("1", "replica"));
        assertFalse(ImportValues.parseBoolean("false", "replica"));
        assertFalse(ImportValues.parseBoolean("No", "replica"));
        assertFalse(ImportValues.parseBoolean("0", "replica"));
        assertFalse(ImportValues.parseBoolean("", "replica"));
    }

    @Test
    void booleanInvalidThrows() {
        assertThrows(InvalidFieldValueException.class,
                () -> ImportValues.parseBoolean("quizas", "destacado"));
    }

    // --- Género y concentración ---

    @Test
    void generoTolerantToCaseAndAccents() {
        assertEquals(Genero.HOMBRE, ImportValues.parseGenero("hombre"));
        assertEquals(Genero.MUJER, ImportValues.parseGenero(" MUJER "));
        assertEquals(Genero.UNISEX, ImportValues.parseGenero("unisex"));
    }

    @Test
    void generoMissingOrInvalidThrows() {
        assertThrows(InvalidFieldValueException.class, () -> ImportValues.parseGenero(""));
        InvalidFieldValueException e = assertThrows(InvalidFieldValueException.class,
                () -> ImportValues.parseGenero("robot"));
        assertTrue(e.getMessage().contains("HOMBRE, MUJER, UNISEX"));
    }

    @Test
    void concentracionOptionalAndTolerant() {
        assertNull(ImportValues.parseConcentracion(""));
        assertEquals(Concentracion.EDT, ImportValues.parseConcentracion("edt"));
        assertEquals(Concentracion.PARFUM, ImportValues.parseConcentracion("Parfum"));
        assertThrows(InvalidFieldValueException.class,
                () -> ImportValues.parseConcentracion("x"));
    }

    // --- Claves de columna y familias ---

    @Test
    void columnKeysAreNormalized() {
        assertEquals("presentacionml", ImportValues.normalizeKey("presentacion_ml"));
        assertEquals("presentacionml", ImportValues.normalizeKey("presentacionMl"));
        assertEquals("preciooferta", ImportValues.normalizeKey("Precio_Oferta"));
        assertEquals("familia", ImportValues.normalizeKey("familia_olfativa"));
        assertEquals("familia", ImportValues.normalizeKey("Familia Olfativa"));
    }

    @Test
    void familiaKeyIsCaseAndAccentInsensitive() {
        assertEquals("citrica", ImportValues.normalizeFamiliaKey("Cítrica"));
        assertEquals("oriente/ambarada", ImportValues.normalizeFamiliaKey("  Orienté/Ambarada "));
    }

    @Test
    void productKeyIsCaseInsensitive() {
        assertEquals(ImportValues.productKey("Aqua", "Marca", 100),
                ImportValues.productKey("aQUA", "MARCA", 100));
    }

    // --- Enteros e id ---

    @Test
    void integerParsing() {
        assertEquals(100, ImportValues.parseIntegerOrNull("100", "La presentación"));
        assertNull(ImportValues.parseIntegerOrNull("", "El stock"));
        assertThrows(InvalidFieldValueException.class,
                () -> ImportValues.parseIntegerOrNull("10.5", "El stock"));
    }

    @Test
    void idParsing() {
        assertEquals(7L, ImportValues.parseIdOrNull(" 7 "));
        assertNull(ImportValues.parseIdOrNull(""));
        assertThrows(InvalidFieldValueException.class, () -> ImportValues.parseIdOrNull("abc"));
    }
}
