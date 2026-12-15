package com.isabelperfumes.catalog;

import java.math.BigDecimal;
import java.util.List;

import com.isabelperfumes.common.BadRequestException;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

        assertEquals("El precio es obligatorio", exception.getMessage());
    }

    @Test
    void negativePriceThrowsWithPrecioMessage() {
        BadRequestException exception = assertThrows(BadRequestException.class,
                () -> PerfumeRules.validate(new BigDecimal("-1000"), null, 5, 100));

        assertEquals("El precio no puede ser negativo", exception.getMessage());
    }

    @Test
    void nullStockThrows() {
        BadRequestException exception = assertThrows(BadRequestException.class,
                () -> PerfumeRules.validate(new BigDecimal("15000"), null, null, 100));

        assertEquals("El stock es obligatorio", exception.getMessage());
    }

    @Test
    void negativeStockThrows() {
        BadRequestException exception = assertThrows(BadRequestException.class,
                () -> PerfumeRules.validate(new BigDecimal("15000"), null, -5, 100));

        assertEquals("El stock no puede ser negativo", exception.getMessage());
    }

    @Test
    void nullPresentationThrows() {
        BadRequestException exception = assertThrows(BadRequestException.class,
                () -> PerfumeRules.validate(new BigDecimal("15000"), null, 5, null));

        assertEquals("La presentación es obligatoria", exception.getMessage());
    }

    @Test
    void zeroPresentationThrows() {
        BadRequestException exception = assertThrows(BadRequestException.class,
                () -> PerfumeRules.validate(new BigDecimal("15000"), null, 5, 0));

        assertEquals("La presentación debe ser mayor a 0 ml", exception.getMessage());
    }

    @Test
    void negativePresentationThrows() {
        BadRequestException exception = assertThrows(BadRequestException.class,
                () -> PerfumeRules.validate(new BigDecimal("15000"), null, 5, -1));

        assertEquals("La presentación debe ser mayor a 0 ml", exception.getMessage());
    }

    @Test
    void offerEqualToPriceThrows() {
        BadRequestException exception = assertThrows(BadRequestException.class,
                () -> PerfumeRules.validate(new BigDecimal("15000"), new BigDecimal("15000"),
                        5, 100));

        assertEquals("El precio de oferta debe ser menor al precio", exception.getMessage());
    }

    @Test
    void offerNegativeThrows() {
        BadRequestException exception = assertThrows(BadRequestException.class,
                () -> PerfumeRules.validate(new BigDecimal("15000"), new BigDecimal("-500"), 5, 100));

        assertEquals("El precio de oferta no puede ser negativo", exception.getMessage());
    }

    @Test
    void multipleErrorsAccumulated() {
        // Cuando hay varios errores, collectErrors los acumula y validate los une con "; "
        BadRequestException exception = assertThrows(BadRequestException.class,
                () -> PerfumeRules.validate(null, null, null, null));

        // El mensaje es un join con "; " de todos los errores acumulados.
        String msg = exception.getMessage();
        assertTrue(msg.contains("La presentación es obligatoria"));
        assertTrue(msg.contains("El precio es obligatorio"));
        assertTrue(msg.contains("El stock es obligatorio"));
        // Deben aparecer los 3 mensajes separados por "; "
        String[] parts = msg.split("; ");
        assertEquals(3, parts.length);
    }

    @Test
    void multipleErrorsAccumulatedMixed() {
        // Precio negativo, stock negativo, oferta inválida, presentación OK
        BadRequestException exception = assertThrows(BadRequestException.class,
                () -> PerfumeRules.validate(new BigDecimal("-1000"), new BigDecimal("2000"), -3, 100));

        String msg = exception.getMessage();
        assertTrue(msg.contains("El precio no puede ser negativo"));
        assertTrue(msg.contains("El stock no puede ser negativo"));
        assertTrue(msg.contains("El precio de oferta debe ser menor al precio"));
        // Tres mensajes
        String[] parts = msg.split("; ");
        assertEquals(3, parts.length);
    }

    @Test
    void noErrorsDoesNotThrow() {
        PerfumeRules.validate(new BigDecimal("15000"), new BigDecimal("10000"), 5, 100);
        // Si no hay errores, no lanza excepción
    }

    @Test
    void collectErrorsAccumulatesAllMessagesWithoutThrowing() {
        // Modo acumulación: todos los mensajes a la vez, en orden de reglas,
        // sin lanzar excepción (lo usa el preview de import).
        List<String> errores = PerfumeRules.collectErrors(
                new BigDecimal("-1000"), new BigDecimal("20000"), -5, -3);

        assertEquals(List.of(
                "La presentación debe ser mayor a 0 ml",
                "El precio no puede ser negativo",
                "El stock no puede ser negativo",
                "El precio de oferta debe ser menor al precio"), errores);
    }

    @Test
    void collectErrorsReturnsEmptyListWhenDataIsValid() {
        List<String> errores = PerfumeRules.collectErrors(
                new BigDecimal("15000"), new BigDecimal("10000"), 100, 5);

        assertTrue(errores.isEmpty());
    }
}
