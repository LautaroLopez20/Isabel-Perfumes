package com.isabelperfumes.auth;

import com.isabelperfumes.AbstractIntegrationTest;
import com.isabelperfumes.admin.AdminUser;
import com.isabelperfumes.admin.AdminUserRepository;

import jakarta.servlet.http.HttpSession;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

    @AfterEach
    void removeTestAdmin() {
        adminUserRepository.findByUsername(USERNAME).ifPresent(adminUserRepository::delete);
    }

    @Test
    void loginRotatesSessionId() throws Exception {
        adminUserRepository.findByUsername(USERNAME).ifPresent(adminUserRepository::delete);
        adminUserRepository.save(new AdminUser(USERNAME, passwordEncoder.encode(PASSWORD)));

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
}
