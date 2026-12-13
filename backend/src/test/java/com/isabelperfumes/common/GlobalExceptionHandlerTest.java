package com.isabelperfumes.common;

import com.isabelperfumes.imagen.ImageStorageException;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    private static void assertError(ResponseEntity<ErrorResponse> response, HttpStatus status,
                                    String mensajeEsperado) {
        assertEquals(status, response.getStatusCode());
        ErrorResponse body = response.getBody();
        assertNotNull(body);
        assertEquals(status.value(), body.status());
        assertEquals(mensajeEsperado, body.mensaje());
    }

    @Test
    void badRequestMapsTo400WithItsMessage() {
        ResponseEntity<ErrorResponse> response = handler.handleBadRequest(
                new BadRequestException("La presentación debe ser mayor a 0 ml"));

        assertError(response, HttpStatus.BAD_REQUEST, "La presentación debe ser mayor a 0 ml");
    }

    @Test
    void notFoundMapsTo404WithItsMessage() {
        ResponseEntity<ErrorResponse> response =
                handler.handleNotFound(new NotFoundException("Perfume no encontrado"));

        assertError(response, HttpStatus.NOT_FOUND, "Perfume no encontrado");
    }

    @Test
    void conflictMapsTo409WithItsMessage() {
        ResponseEntity<ErrorResponse> response = handler.handleConflict(
                new ConflictException("Ya existe un perfume con ese nombre, marca y presentación"));

        assertError(response, HttpStatus.CONFLICT,
                "Ya existe un perfume con ese nombre, marca y presentación");
    }

    @Test
    void imageStorageFailureMapsTo502WithItsMessage() {
        ResponseEntity<ErrorResponse> response = handler.handleImageStorage(
                new ImageStorageException("Cloudinary no está disponible"));

        assertError(response, HttpStatus.BAD_GATEWAY, "Cloudinary no está disponible");
    }

    @Test
    void maxUploadSizeMapsTo400() {
        ResponseEntity<ErrorResponse> response = handler.handleMaxUploadSize(
                new MaxUploadSizeExceededException(10L * 1024 * 1024));

        assertError(response, HttpStatus.BAD_REQUEST,
                "El archivo supera el tamaño máximo de 10 MB");
    }

    @Test
    void dataIntegrityViolationMapsTo409() {
        ResponseEntity<ErrorResponse> response = handler.handleDataIntegrityViolation(
                new DataIntegrityViolationException("duplicate key value"));

        assertError(response, HttpStatus.CONFLICT,
                "Error de integridad de datos: violación de restricción o dato duplicado");
    }

    @Test
    void typeMismatchMapsTo400NamingTheParameter() {
        MethodArgumentTypeMismatchException exception = new MethodArgumentTypeMismatchException(
                "abc", Integer.class, "page", null, null);

        ResponseEntity<ErrorResponse> response = handler.handleTypeMismatch(exception);

        assertError(response, HttpStatus.BAD_REQUEST, "Valor inválido para el parámetro 'page'");
    }

    @Test
    void beanValidationMapsTo400JoiningFieldMessages() {
        BeanPropertyBindingResult bindingResult =
                new BeanPropertyBindingResult(new Object(), "perfumeRequest");
        bindingResult.addError(new FieldError(
                "perfumeRequest", "nombre", "El nombre es obligatorio"));
        bindingResult.addError(new FieldError(
                "perfumeRequest", "precio", "El precio es obligatorio"));
        MethodArgumentNotValidException exception =
                new MethodArgumentNotValidException(null, bindingResult);

        ResponseEntity<ErrorResponse> response = handler.handleMethodArgumentNotValid(exception);

        assertError(response, HttpStatus.BAD_REQUEST,
                "El nombre es obligatorio; El precio es obligatorio");
    }
}
