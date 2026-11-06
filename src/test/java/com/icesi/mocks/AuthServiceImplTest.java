package com.icesi.mocks;

import com.icesi.security.CustomUserDetailsService;
import com.icesi.security.IJwtService;
import com.icesi.security.SecurityUser;
import com.icesi.security.TestAccounts;
import com.icesi.service.impl.AuthServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuthServiceImpl: inicio de sesión por API")
class AuthServiceImplTest {

    @Mock
    private CustomUserDetailsService userDetailsService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private IJwtService jwtService;

    @InjectMocks
    private AuthServiceImpl service;

    @Test
    @DisplayName("CA-01 / RN-01: credenciales correctas de una cuenta activa devuelven el token")
    void loginSuccess() {
        SecurityUser user = TestAccounts.securityUserOf(TestAccounts.activeUser());
        when(userDetailsService.loadUserByUsername("laura.perez@icesi.edu.co")).thenReturn(user);
        when(passwordEncoder.matches("password123", user.getPassword())).thenReturn(true);
        when(jwtService.generateToken(user)).thenReturn("token-abc");

        assertEquals("token-abc", service.login("laura.perez@icesi.edu.co", "password123"));
    }

    @Test
    @DisplayName("CA-05 / RN-02: un correo inexistente responde Credenciales inválidas.")
    void loginUnknownEmail() {
        when(userDetailsService.loadUserByUsername("nadie@icesi.edu.co"))
                .thenThrow(new UsernameNotFoundException("no existe"));

        BadCredentialsException ex = assertThrows(BadCredentialsException.class,
                () -> service.login("nadie@icesi.edu.co", "password123"));

        assertEquals("Credenciales inválidas.", ex.getMessage());
        verify(jwtService, never()).generateToken(any());
    }

    @Test
    @DisplayName("CA-04 / RN-02: una contraseña incorrecta responde Credenciales inválidas.")
    void loginWrongPassword() {
        SecurityUser user = TestAccounts.securityUserOf(TestAccounts.activeUser());
        when(userDetailsService.loadUserByUsername("laura.perez@icesi.edu.co")).thenReturn(user);
        when(passwordEncoder.matches("mala", user.getPassword())).thenReturn(false);

        BadCredentialsException ex = assertThrows(BadCredentialsException.class,
                () -> service.login("laura.perez@icesi.edu.co", "mala"));

        assertEquals("Credenciales inválidas.", ex.getMessage());
        verify(jwtService, never()).generateToken(any());
    }

    @Test
    @DisplayName("CA-06 / RN-01 / RN-02: una cuenta inactiva con contraseña correcta no recibe token")
    void loginInactiveAccount() {
        SecurityUser user = TestAccounts.securityUserOf(TestAccounts.inactiveUser());
        when(userDetailsService.loadUserByUsername("camilo.inactivo@icesi.edu.co")).thenReturn(user);
        when(passwordEncoder.matches("password123", user.getPassword())).thenReturn(true);

        BadCredentialsException ex = assertThrows(BadCredentialsException.class,
                () -> service.login("camilo.inactivo@icesi.edu.co", "password123"));

        assertEquals("Credenciales inválidas.", ex.getMessage());
        verify(jwtService, never()).generateToken(any());
    }

    @Test
    @DisplayName("CA-03 / RN-10: el correo se entrega tal cual a CustomUserDetailsService, que lo normaliza")
    void loginDelegatesEmailNormalization() {
        SecurityUser user = TestAccounts.securityUserOf(TestAccounts.activeUser());
        when(userDetailsService.loadUserByUsername("  LAURA.PEREZ@icesi.edu.co ")).thenReturn(user);
        when(passwordEncoder.matches("password123", user.getPassword())).thenReturn(true);
        when(jwtService.generateToken(user)).thenReturn("token-abc");

        assertEquals("token-abc", service.login("  LAURA.PEREZ@icesi.edu.co ", "password123"));
    }
}
