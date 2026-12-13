package com.isabelperfumes.config;

import com.isabelperfumes.admin.AdminUser;
import com.isabelperfumes.admin.AdminUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.security.crypto.password.PasswordEncoder;

@Component
public class AdminUserSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminUserSeeder.class);

    private final AdminUserRepository adminUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminUsername;
    private final String adminPassword;

    public AdminUserSeeder(AdminUserRepository adminUserRepository,
                           PasswordEncoder passwordEncoder,
                           @Value("${ADMIN_USERNAME:}") String adminUsername,
                           @Value("${ADMIN_PASSWORD:}") String adminPassword) {
        this.adminUserRepository = adminUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminUsername = adminUsername;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(String... args) {
        if (adminUsername == null || adminUsername.isBlank() || adminPassword == null || adminPassword.isBlank()) {
            log.warn("ADMIN_USERNAME o ADMIN_PASSWORD no definidos; no se crea el usuario administrador inicial");
            return;
        }
        if (adminUserRepository.findByUsername(adminUsername).isPresent()) {
            log.info("El usuario administrador ya existe; no se sobrescribe la contraseña");
            return;
        }
        adminUserRepository.save(new AdminUser(adminUsername, passwordEncoder.encode(adminPassword)));
        log.info("Usuario administrador inicial creado");
    }
}
