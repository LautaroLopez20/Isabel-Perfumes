package com.isabelperfumes.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.isabelperfumes.common.ErrorResponse;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.InsufficientAuthenticationException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RestAuthenticationEntryPointTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RestAuthenticationEntryPoint entryPoint =
            new RestAuthenticationEntryPoint(objectMapper);

    @Test
    void responds401WithJsonErrorResponse() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/admin/perfumes");
        MockHttpServletResponse response = new MockHttpServletResponse();

        entryPoint.commence(request, response,
                new InsufficientAuthenticationException("Sesión no iniciada"));

        assertEquals(401, response.getStatus());
        assertEquals("application/json;charset=UTF-8", response.getContentType());

        ErrorResponse body = objectMapper.readValue(
                response.getContentAsString(), ErrorResponse.class);
        assertEquals(401, body.status());
        assertEquals("Se requiere autenticación", body.mensaje());
    }
}