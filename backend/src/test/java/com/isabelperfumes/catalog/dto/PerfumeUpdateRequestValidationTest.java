package com.isabelperfumes.catalog.dto;

import java.math.BigDecimal;
import java.util.Set;

import com.isabelperfumes.catalog.Concentracion;
import com.isabelperfumes.catalog.Genero;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * El request de edición comparte con el de creación las reglas de stock y
 * oferta; un PUT inválido no debe llegar al servicio.
 */
class PerfumeUpdateRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private PerfumeUpdateRequest request(BigDecimal precio, BigDecimal precioOferta,
                                         Integer stock) {
        return new PerfumeUpdateRequest("Bleu de Chanel EDP", "Chanel", false, null, 1L,
                Genero.HOMBRE, 150, Concentracion.PARFUM, precio, precioOferta, stock,
                false, false, null);
    }

    @Test
    void negativeStockIsRejected() {
        Set<ConstraintViolation<PerfumeUpdateRequest>> violations =
                validator.validate(request(new BigDecimal("125000"), null, -1));

        assertFalse(violations.isEmpty());
        assertTrue(violations.stream().anyMatch(v -> v.getMessage().contains("stock")));
    }

    @Test
    void offerPriceEqualToPriceIsRejected() {
        Set<ConstraintViolation<PerfumeUpdateRequest>> violations =
                validator.validate(request(new BigDecimal("125000"), new BigDecimal("125000"), 5));

        assertFalse(violations.isEmpty());
        assertTrue(violations.stream().anyMatch(v -> v.getMessage().contains("oferta")));
    }

    @Test
    void offerPriceGreaterThanPriceIsRejected() {
        Set<ConstraintViolation<PerfumeUpdateRequest>> violations =
                validator.validate(request(new BigDecimal("125000"), new BigDecimal("130000"), 5));

        assertFalse(violations.isEmpty());
        assertTrue(violations.stream().anyMatch(v -> v.getMessage().contains("oferta")));
    }
}
