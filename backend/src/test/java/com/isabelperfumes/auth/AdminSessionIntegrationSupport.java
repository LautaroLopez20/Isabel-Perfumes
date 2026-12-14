package com.isabelperfumes.auth;

import com.isabelperfumes.AbstractIntegrationTest;
import com.isabelperfumes.admin.AdminUser;
import com.isabelperfumes.admin.AdminUserRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base para tests de integración del admin con una sesión HTTP real: crea un
 * administrador BCrypt, hace login vía MockMvc y expone la sesión autenticada
 * para las peticiones a /api/admin/**. Limpia el usuario QA al finalizar.
 */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class AdminSessionIntegrationSupport extends AbstractIntegrationTest {

    protected static final String ADMIN_USERNAME = "qa-admin-integration";
    protected static final String ADMIN_PASSWORD = "PerfumeQA2026!";

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected AdminUserRepository adminUserRepository;

    @Autowired
    protected PasswordEncoder passwordEncoder;

    protected MockHttpSession adminSession;

    @BeforeEach
    void loginAsAdmin() throws Exception {
        adminUserRepository.findByUsername(ADMIN_USERNAME).ifPresent(adminUserRepository::delete);
        adminUserRepository.saveAndFlush(new AdminUser(ADMIN_USERNAME,
                passwordEncoder.encode(ADMIN_PASSWORD)));

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(("{\"username\":\"" + ADMIN_USERNAME + "\",\"password\":\""
                                + ADMIN_PASSWORD + "\"}")
                                .getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                .andExpect(status().isOk())
                .andReturn();

        adminSession = (MockHttpSession) result.getRequest().getSession(false);
        assertNotNull(adminSession, "El login real debe dejar una sesión HTTP autenticada");
    }

    @AfterEach
    void removeAdminUser() {
        adminUserRepository.findByUsername(ADMIN_USERNAME).ifPresent(adminUserRepository::delete);
    }
}
