package com.isabelperfumes.auth;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.isabelperfumes.AbstractIntegrationTest;
import com.isabelperfumes.admin.AdminUser;
import com.isabelperfumes.admin.AdminUserRepository;

import jakarta.servlet.http.HttpSession;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Flujo real de sesión del administrador: login, cookie de sesión, /me,
 * logout y reutilización de una cookie ya invalidada.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
class AuthSessionIntegrationTest extends AbstractIntegrationTest {

    private static final String USERNAME = "qa-session-admin";
    private static final String PASSWORD = "PerfumeQA2026!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdminUserRepository adminUserRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private TestRestTemplate restTemplate;

    @AfterEach
    void removeTestAdmin() {
        adminUserRepository.findByUsername(USERNAME).ifPresent(adminUserRepository::delete);
    }

    private void createTestAdmin() {
        adminUserRepository.findByUsername(USERNAME).ifPresent(adminUserRepository::delete);
        adminUserRepository.save(new AdminUser(USERNAME, passwordEncoder.encode(PASSWORD)));
    }

    @Test
    void loginRotatesSessionId() throws Exception {
        createTestAdmin();

        // Sesión anónima previa (como la que deja navegar el catálogo público).
        MockHttpSession preLoginSession = new MockHttpSession();
        MvcResult publicRequest = mockMvc.perform(get("/api/public/config").session(preLoginSession))
                .andExpect(status().isOk())
                .andReturn();
        HttpSession sessionBefore = publicRequest.getRequest().getSession(false);
        assertNotNull(sessionBefore, "La request previa debe dejar una sesión HTTP viva");
        String jsessionIdBefore = sessionBefore.getId();

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .session(preLoginSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + USERNAME + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();

        HttpSession sessionAfter = loginResult.getRequest().getSession(false);
        assertNotNull(sessionAfter, "Después del login debe existir una sesión autenticada");
        assertNotEquals(jsessionIdBefore, sessionAfter.getId(),
                "El login debe rotar el JSESSIONID para prevenir session fixation");
    }

    @Test
    void loginIssuesSessionCookieAndLogoutInvalidatesIt() {
        createTestAdmin();

        HttpHeaders loginHeaders = new HttpHeaders();
        loginHeaders.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<String> loginResponse = restTemplate.postForEntity(
                "/api/auth/login",
                new HttpEntity<>(Map.of("username", USERNAME, "password", PASSWORD), loginHeaders),
                String.class);

        assertEquals(HttpStatus.OK, loginResponse.getStatusCode(),
                "El login con credenciales válidas debe responder 200, body=" + loginResponse.getBody());
        assertNotNull(loginResponse.getBody(), "El login debe devolver el usuario autenticado");
        assertTrue(loginResponse.getBody().contains(USERNAME),
                "El body del login debe contener el username: " + loginResponse.getBody());

        List<String> setCookies = loginResponse.getHeaders().get(HttpHeaders.SET_COOKIE);
        assertNotNull(setCookies, "El login debe enviar Set-Cookie (sesión HTTP)");
        String sessionSetCookie = setCookies.stream()
                .filter(cookie -> cookie.startsWith("JSESSIONID="))
                .findFirst()
                .orElse(null);
        assertNotNull(sessionSetCookie,
                "El login debe emitir una cookie JSESSIONID, cookies recibidas=" + setCookies);

        String lowerCaseCookie = sessionSetCookie.toLowerCase(Locale.ROOT);
        assertTrue(lowerCaseCookie.contains("httponly"),
                "La cookie de sesión debe ser HttpOnly (SPEC 10): " + sessionSetCookie);
        assertTrue(lowerCaseCookie.replace(" ", "").contains("samesite=strict"),
                "La cookie de sesión debe ser SameSite=Strict (SPEC 10): " + sessionSetCookie);

        String sessionCookie = sessionSetCookie.split(";", 2)[0];
        HttpHeaders authenticatedHeaders = new HttpHeaders();
        authenticatedHeaders.add(HttpHeaders.COOKIE, sessionCookie);

        ResponseEntity<String> meResponse = restTemplate.exchange(
                "/api/auth/me", HttpMethod.GET, new HttpEntity<>(authenticatedHeaders), String.class);
        assertEquals(HttpStatus.OK, meResponse.getStatusCode(),
                "Con la cookie de sesión /api/auth/me debe responder 200");
        assertNotNull(meResponse.getBody(), "/api/auth/me debe devolver el usuario");
        assertTrue(meResponse.getBody().contains(USERNAME),
                "/api/auth/me debe devolver el username autenticado: " + meResponse.getBody());

        ResponseEntity<String> logoutResponse = restTemplate.exchange(
                "/api/auth/logout", HttpMethod.POST, new HttpEntity<>(authenticatedHeaders), String.class);
        assertEquals(HttpStatus.OK, logoutResponse.getStatusCode(),
                "El logout con sesión válida debe responder 200");

        ResponseEntity<String> meAfterLogout = restTemplate.exchange(
                "/api/auth/me", HttpMethod.GET, new HttpEntity<>(authenticatedHeaders), String.class);
        assertEquals(HttpStatus.UNAUTHORIZED, meAfterLogout.getStatusCode(),
                "Reutilizar la cookie de una sesión cerrada debe responder 401");
        assertTrue(meAfterLogout.getHeaders().getContentType() != null
                        && meAfterLogout.getHeaders().getContentType().isCompatibleWith(
                                MediaType.APPLICATION_JSON),
                "El 401 tras logout debe ser JSON");
    }
}
