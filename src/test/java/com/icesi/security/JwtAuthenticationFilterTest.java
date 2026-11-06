package com.icesi.security;

import io.jsonwebtoken.MalformedJwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("JwtAuthenticationFilter: autenticación por token en /rest/**")
class JwtAuthenticationFilterTest {

    @Mock
    private IJwtService jwtService;

    @Mock
    private CustomUserDetailsService userDetailsService;

    @Mock
    private FilterChain chain;

    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private JwtAuthenticationFilter filter() {
        return new JwtAuthenticationFilter(jwtService, userDetailsService);
    }

    @Test
    @DisplayName("CA-14: sin cabecera Authorization no autentica y la cadena continúa")
    void withoutHeader() throws Exception {
        filter().doFilter(request, response, chain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("CA-14: un esquema distinto de Bearer no autentica")
    void basicScheme() throws Exception {
        request.addHeader("Authorization", "Basic dXNlcjpwYXNz");

        filter().doFilter(request, response, chain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("CA-12: token válido y usuario activo ponen el SecurityUser como principal")
    void validToken() throws Exception {
        SecurityUser user = TestAccounts.securityUserOf(TestAccounts.activeUser());
        request.addHeader("Authorization", "Bearer token-ok");
        when(jwtService.extractUsername("token-ok")).thenReturn("laura.perez@icesi.edu.co");
        when(userDetailsService.loadUserByUsername("laura.perez@icesi.edu.co")).thenReturn(user);

        filter().doFilter(request, response, chain);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        SecurityUser principal = assertInstanceOf(SecurityUser.class, auth.getPrincipal());
        assertEquals(2L, principal.getId());
        assertEquals("laura.perez@icesi.edu.co", principal.getUsername());
        assertEquals("Laura Pérez", principal.getFullName());
        assertTrue(auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_USER")));
        assertTrue(auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("FINANCE_READ")));
        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("RN-05: las autoridades salen de la BD aunque el token diga otras")
    void authoritiesComeFromDatabase() throws Exception {
        SecurityUser user = TestAccounts.securityUserOf(TestAccounts.activeUser());
        // El token de TestTokens declara solo ROLE_USER; la BD (el SecurityUser) tiene además permisos.
        String secret = TestTokens.newSecret();
        String token = TestTokens.valid(secret, user);
        request.addHeader("Authorization", "Bearer " + token);
        when(jwtService.extractUsername(token)).thenReturn(user.getUsername());
        when(userDetailsService.loadUserByUsername(user.getUsername())).thenReturn(user);

        filter().doFilter(request, response, chain);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertTrue(auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("SAVINGS_MANAGE")));
    }

    @Test
    @DisplayName("CA-15 / RN-06: un token inválido no autentica, no propaga la excepción y la cadena continúa")
    void invalidToken() throws Exception {
        request.addHeader("Authorization", "Bearer basura");
        when(jwtService.extractUsername("basura")).thenThrow(new MalformedJwtException("mal formado"));

        assertDoesNotThrow(() -> filter().doFilter(request, response, chain));

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("CA-18: un usuario que ya no existe no autentica")
    void unknownUser() throws Exception {
        request.addHeader("Authorization", "Bearer token-ok");
        when(jwtService.extractUsername("token-ok")).thenReturn("fantasma@icesi.edu.co");
        when(userDetailsService.loadUserByUsername("fantasma@icesi.edu.co"))
                .thenThrow(new UsernameNotFoundException("no existe"));

        filter().doFilter(request, response, chain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("CA-17: un usuario inactivo no autentica")
    void inactiveUser() throws Exception {
        SecurityUser user = TestAccounts.securityUserOf(TestAccounts.inactiveUser());
        request.addHeader("Authorization", "Bearer token-ok");
        when(jwtService.extractUsername("token-ok")).thenReturn(user.getUsername());
        when(userDetailsService.loadUserByUsername(user.getUsername())).thenReturn(user);

        filter().doFilter(request, response, chain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("RN-06: una excepción de la cadena posterior se propaga y no se traga")
    void downstreamExceptionPropagates() throws Exception {
        FilterChain failing = mock(FilterChain.class);
        doThrow(new ServletException("falla aguas abajo")).when(failing).doFilter(any(), any());

        assertThrows(ServletException.class, () -> filter().doFilter(request, response, failing));
    }
}
