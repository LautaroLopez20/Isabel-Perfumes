package com.isabelperfumes.auth;

import com.isabelperfumes.admin.AdminUser;
import com.isabelperfumes.admin.AdminUserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthControllerTest {

    private final AuthenticationManager authenticationManager = mock(AuthenticationManager.class);
    private final SecurityContextRepository securityContextRepository = mock(SecurityContextRepository.class);
    private final LoginAttemptService loginAttemptService = mock(LoginAttemptService.class);
    private final AdminUserRepository adminUserRepository = mock(AdminUserRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);

    private final AuthController controller =
            new AuthController(authenticationManager, securityContextRepository, loginAttemptService, adminUserRepository, passwordEncoder);

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void setAuthenticated(String username) {
        Authentication authentication = new UsernamePasswordAuthenticationToken(username, null, List.of());
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
    }

    @Test
    void loginSuccessSavesSecurityContextAndResetsAttempts() throws Exception {
        when(loginAttemptService.isLocked("admin", "127.0.0.1")).thenReturn(false);
        Authentication authentication =
                new UsernamePasswordAuthenticationToken("admin", null, List.of());
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(authentication);
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        ResponseEntity<?> result = controller.login(new LoginRequest("admin", "secret"), request, response);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        LoginResponse body = (LoginResponse) result.getBody();
        assertEquals("admin", body.username());
        verify(loginAttemptService).reset("admin", "127.0.0.1");
        verify(securityContextRepository).saveContext(any(SecurityContext.class),
                any(HttpServletRequest.class), any(HttpServletResponse.class));
    }

    @Test
    void loginWithBadCredentialsRegistersFailureAndReturns401() throws Exception {
        when(loginAttemptService.isLocked("admin", "127.0.0.1")).thenReturn(false);
        doThrow(new BadCredentialsException("bad"))
                .when(authenticationManager)
                .authenticate(any(UsernamePasswordAuthenticationToken.class));
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        ResponseEntity<?> result = controller.login(new LoginRequest("admin", "wrong"), request, response);

        assertEquals(HttpStatus.UNAUTHORIZED, result.getStatusCode());
        verify(loginAttemptService).registerFailure("admin", "127.0.0.1");
    }

    @Test
    void loginWhenLockedReturns429() throws Exception {
        when(loginAttemptService.isLocked("admin", "127.0.0.1")).thenReturn(true);
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        ResponseEntity<?> result = controller.login(new LoginRequest("admin", "secret"), request, response);

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, result.getStatusCode());
        verify(authenticationManager, never()).authenticate(any(UsernamePasswordAuthenticationToken.class));
    }

    @Test
    void meReturnsCurrentUsername() {
        setAuthenticated("admin");
        ResponseEntity<?> result = controller.me();
        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals("admin", ((MeResponse) result.getBody()).username());
    }

    @Test
    void logoutClearsContextAndInvalidatesSession() {
        setAuthenticated("admin");
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        request.setSession(session);

        ResponseEntity<LogoutResponse> result = controller.logout(request);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void changePasswordUpdatesStoredHash() {
        setAuthenticated("admin");
        AdminUser adminUser = new AdminUser("admin", "encoded-current");
        when(adminUserRepository.findByUsername("admin")).thenReturn(Optional.of(adminUser));
        when(passwordEncoder.matches("current", "encoded-current")).thenReturn(true);
        when(passwordEncoder.encode("newpass123")).thenReturn("encoded-new");

        ResponseEntity<?> result = controller.changePassword(new PasswordChangeRequest("current", "newpass123"));

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals("admin", ((PasswordChangeResponse) result.getBody()).username());
        assertEquals("encoded-new", adminUser.getPasswordHash());
        verify(adminUserRepository).save(adminUser);
    }

    @Test
    void changePasswordWithWrongCurrentPasswordReturns401() {
        setAuthenticated("admin");
        AdminUser adminUser = new AdminUser("admin", "encoded-current");
        when(adminUserRepository.findByUsername("admin")).thenReturn(Optional.of(adminUser));
        when(passwordEncoder.matches("wrong", "encoded-current")).thenReturn(false);

        ResponseEntity<?> result = controller.changePassword(new PasswordChangeRequest("wrong", "newpass123"));

        assertEquals(HttpStatus.UNAUTHORIZED, result.getStatusCode());
    }

    @Test
    void changePasswordSameAsCurrentReturns400() {
        setAuthenticated("admin");
        AdminUser adminUser = new AdminUser("admin", "encoded-current");
        when(adminUserRepository.findByUsername("admin")).thenReturn(Optional.of(adminUser));
        // La actual y la nueva coinciden con el hash almacenado.
        when(passwordEncoder.matches("secret123", "encoded-current")).thenReturn(true);

        ResponseEntity<?> result = controller.changePassword(new PasswordChangeRequest("secret123", "secret123"));

        assertEquals(HttpStatus.BAD_REQUEST, result.getStatusCode());
        assertEquals("encoded-current", adminUser.getPasswordHash());
        verify(adminUserRepository, never()).save(adminUser);
        verify(passwordEncoder, never()).encode(any());
    }
}
