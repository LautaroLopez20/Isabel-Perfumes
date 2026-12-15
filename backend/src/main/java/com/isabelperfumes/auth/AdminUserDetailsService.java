package com.isabelperfumes.auth;

import com.isabelperfumes.admin.AdminUser;
import com.isabelperfumes.admin.AdminUserRepository;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import java.util.Optional;
import java.util.List;

@Service
public class AdminUserDetailsService implements UserDetailsService {

    private final AdminUserRepository adminUserRepository;

    public AdminUserDetailsService(AdminUserRepository adminUserRepository) {
        this.adminUserRepository = adminUserRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        Optional<AdminUser> adminUser = adminUserRepository.findByUsername(username);
        if (adminUser.isEmpty()) {
            throw new UsernameNotFoundException("Usuario no encontrado: " + username);
        }
        AdminUser user = adminUser.get();
        return User.withUsername(user.getUsername())
                .password(user.getPasswordHash())
                .authorities(List.of())
                .build();
    }
}