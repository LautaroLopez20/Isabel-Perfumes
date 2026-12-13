package com.isabelperfumes.auth;

import java.util.Set;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordChangeRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void sevenCharacterNewPasswordIsRejected() {
        Set<ConstraintViolation<PasswordChangeRequest>> violations =
                validator.validate(new PasswordChangeRequest("actual-segura", "1234567"));

        assertFalse(violations.isEmpty());
        assertTrue(violations.stream()
                .anyMatch(v -> v.getMessage().contains("al menos 8 caracteres")));
    }

    @Test
    void eightCharacterNewPasswordIsAccepted() {
        Set<ConstraintViolation<PasswordChangeRequest>> violations =
                validator.validate(new PasswordChangeRequest("actual-segura", "12345678"));

        assertTrue(violations.isEmpty());
    }
}
