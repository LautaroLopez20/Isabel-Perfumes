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
 * Valida que Bean Validation aplique las reglas del request de perfume,
 * incluida la validación cruzada precioOferta &lt; precio.
 */
class PerfumeRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private PerfumeCreateRequest request(BigDecimal precio, BigDecimal precioOferta, Integer stock) {
        return new PerfumeCreateRequest("Aqua", "Marca", false, null, 1L, Genero.UNISEX, 100,
                Concentracion.EDT, precio, precioOferta, stock, false, false, null);
    }

    @Test
    void offerPriceEqualToPriceIsRejected() {
        Set<ConstraintViolation<PerfumeCreateRequest>> violations =
                validator.validate(request(new BigDecimal("10000"), new BigDecimal("10000"), 5));

        assertFalse(violations.isEmpty());
        assertTrue(violations.stream().anyMatch(v -> v.getMessage().contains("oferta")));
    }

    @Test
    void offerPriceGreaterThanPriceIsRejected() {
        Set<ConstraintViolation<PerfumeCreateRequest>> violations =
                validator.validate(request(new BigDecimal("10000"), new BigDecimal("12000"), 5));

        assertFalse(violations.isEmpty());
    }

    @Test
    void nullOfferPriceIsValid() {
        Set<ConstraintViolation<PerfumeCreateRequest>> violations =
                validator.validate(request(new BigDecimal("10000"), null, 5));

        assertTrue(violations.isEmpty());
    }

    @Test
    void negativeStockIsRejected() {
        Set<ConstraintViolation<PerfumeCreateRequest>> violations =
                validator.validate(request(new BigDecimal("10000"), null, -1));

        assertFalse(violations.isEmpty());
    }

    @Test
    void blankNombreIsRejected() {
        PerfumeCreateRequest request = new PerfumeCreateRequest(" ", "Marca", false, null, 1L,
                Genero.UNISEX, 100, Concentracion.EDT, new BigDecimal("10000"), null, 5,
                false, false, null);

        Set<ConstraintViolation<PerfumeCreateRequest>> violations = validator.validate(request);

        assertFalse(violations.isEmpty());
    }
}
