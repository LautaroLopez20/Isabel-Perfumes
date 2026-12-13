package com.isabelperfumes.catalog;

import java.math.BigDecimal;

import com.isabelperfumes.common.BadRequestException;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Reglas numéricas compartidas por el CRUD y la importación: precio, stock,
 * presentación y precio de oferta. Cada caso inválido debe fallar con el
 * mensaje de dominio que ve el admin.
 */
class PerfumeRulesTest {

    @Test
    void nullPriceThrowsWithPrecioMessage() {
        BadRequestException exception = assertThrows(BadRequestException.class,
                () -> PerfumeRules.validate(null, null, 5, 100));

        assertEquals("El precio no puede ser negativo", exception.getMessage());
    }

    @Test
    void nullStockThrows() {
        BadRequestException exception = assertThrows(BadRequestException.class,
                () -> PerfumeRules.validate(new BigDecimal("15000"), null, null, 100));

        assertEquals("El stock no puede ser negativo", exception.getMessage());
    }

    @Test
    void nullPresentationThrows() {
        BadRequestException exception = assertThrows(BadRequestException.class,
                () -> PerfumeRules.validate(new BigDecimal("15000"), null, 5, null));

        assertEquals("La presentación debe ser mayor a 0 ml", exception.getMessage());
    }

    @Test
    void zeroPresentationThrows() {
        BadRequestException exception = assertThrows(BadRequestException.class,
                () -> PerfumeRules.validate(new BigDecimal("15000"), null, 5, 0));

        assertEquals("La presentación debe ser mayor a 0 ml", exception.getMessage());
    }

    @Test
    void offerEqualToPriceThrows() {
        BadRequestException exception = assertThrows(BadRequestException.class,
                () -> PerfumeRules.validate(new BigDecimal("15000"), new BigDecimal("15000"),
                        5, 100));

        assertEquals("El precio de oferta debe ser menor al precio", exception.getMessage());
    }
}
