package com.isabelperfumes.config;

import com.isabelperfumes.admin.AdminUser;
import com.isabelperfumes.admin.AdminUserRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminUserSeederTest {

    private final AdminUserRepository adminUserRepository = mock(AdminUserRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);

    @Test
    void createsInitialAdminWithHashedPassword() {
        when(passwordEncoder.encode("secret")).thenReturn("encoded-secret");
        when(adminUserRepository.findByUsername("admin")).thenReturn(Optional.empty());
        AdminUserSeeder seeder = new AdminUserSeeder(adminUserRepository, passwordEncoder, "admin", "secret");

        seeder.run();

        ArgumentCaptor<AdminUser> captor = ArgumentCaptor.forClass(AdminUser.class);
        verify(adminUserRepository).save(captor.capture());
        assertEquals("admin", captor.getValue().getUsername());
        assertEquals("encoded-secret", captor.getValue().getPasswordHash());
    }

    @Test
    void doesNotOverwriteExistingAdmin() {
        AdminUser existing = new AdminUser("admin", "encoded-existing");
        when(adminUserRepository.findByUsername("admin")).thenReturn(Optional.of(existing));
        AdminUserSeeder seeder = new AdminUserSeeder(adminUserRepository, passwordEncoder, "admin", "secret");

        seeder.run();

        verify(adminUserRepository, never()).save(any());
    }

    @Test
    void doesNothingWhenCredentialsAreMissing() {
        AdminUserSeeder seeder = new AdminUserSeeder(adminUserRepository, passwordEncoder, "", "");

        seeder.run();

        verify(adminUserRepository, never()).save(any());
    }

    @Test
    void doesNotCreateAdminWhenOnlyOneCredentialIsMissing() {
        new AdminUserSeeder(adminUserRepository, passwordEncoder, "admin", "").run();
        new AdminUserSeeder(adminUserRepository, passwordEncoder, "", "secret").run();
        new AdminUserSeeder(adminUserRepository, passwordEncoder, "admin", "   ").run();
        new AdminUserSeeder(adminUserRepository, passwordEncoder, "   ", "secret").run();

        verify(adminUserRepository, never()).save(any());
    }
}
