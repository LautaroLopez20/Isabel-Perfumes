package com.isabelperfumes.security;

import com.isabelperfumes.AbstractIntegrationTest;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifica la cadena de seguridad real: los endpoints protegidos responden
 * 401 JSON (nunca HTML ni redirect) y las rutas públicas siguen abiertas sin
 * sesión. El caso de ruta inexistente se prueba también contra el servidor
 * embebido porque MockMvc no ejecuta el dispatch a /error del contenedor.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
class SecurityChainIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void adminEndpointWithoutSessionReturns401JsonErrorResponse() throws Exception {
        mockMvc.perform(get("/api/admin/perfumes"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.mensaje").value("Se requiere autenticación"));
    }

    @Test
    void publicConfigIsAccessibleWithoutSession() throws Exception {
        mockMvc.perform(get("/api/public/config"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.whatsapp").isString())
                .andExpect(jsonPath("$.horarios").isString());
    }

    @Test
    void healthIsAccessibleWithoutSession() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value("OK"));
    }

    @Test
    void meWithoutSessionReturns401JsonErrorResponse() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.mensaje").value("Se requiere autenticación"));
    }

    @Test
    void unknownPublicRouteReturns404AndNeverHtml() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/public/ruta-inexistente-qa"))
                .andExpect(status().isNotFound())
                .andReturn();

        String contentType = result.getResponse().getContentType();
        assertTrue(contentType == null || !contentType.toLowerCase().contains("text/html"),
                "Una ruta inexistente bajo /api/public no debe responder HTML, content-type=" + contentType);
        assertFalse(result.getResponse().getContentAsString().contains("<html"),
                "Una ruta inexistente bajo /api/public no debe devolver una página HTML");
    }

    @Test
    void unknownPublicRouteReturns404JsonOnRealServer() {
        ResponseEntity<String> response = restTemplate.getForEntity(
                "/api/public/ruta-inexistente-qa", String.class);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode(),
                "Una ruta inexistente bajo /api/public debe responder 404");
        assertNotNull(response.getHeaders().getContentType(),
                "Una ruta inexistente bajo /api/public debe responder con content-type");
        assertTrue(response.getHeaders().getContentType().isCompatibleWith(MediaType.APPLICATION_JSON),
                "La respuesta de error debe ser JSON, content-type=" + response.getHeaders().getContentType());
        assertNotNull(response.getBody(), "La respuesta 404 debe tener body");
        assertFalse(response.getBody().contains("<html"),
                "La respuesta no debe ser una página HTML: " + response.getBody());
    }
}
