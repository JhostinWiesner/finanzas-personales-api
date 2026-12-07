package com.icesi.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Objects;
import java.util.Optional;

/**
 * Revisa en cada petición al panel MVC que la cuenta de la sesión siga valiendo. Si se eliminó, está inactiva, perdió
 * el rol {@code ADMIN} o cambió su contraseña, cierra la sesión y no deja ejecutar la petición. Si sigue valiendo, la
 * petición usa sus permisos y datos vigentes.
 * <p>
 * La sesión no se reescribe: conserva el hash de contraseña del momento del login, que es contra el que se compara.
 * Como {@code JwtAuthenticationFilter}, no es un bean: se instancia dentro de la cadena del MVC.
 */
public class AdminSessionFilter extends OncePerRequestFilter {

    private static final String LOGIN_PATH = "/mvc/auth/login";

    private final CustomUserDetailsService userDetailsService;
    private final SecurityContextLogoutHandler logoutHandler = new SecurityContextLogoutHandler();

    public AdminSessionFilter(CustomUserDetailsService userDetailsService) {
        this.userDetailsService = userDetailsService;
    }

    /** El login queda fuera para no descartar el intento de quien vuelve a entrar. */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getRequestURI().equals(request.getContextPath() + LOGIN_PATH);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication current = SecurityContextHolder.getContext().getAuthentication();
        if (current == null || !(current.getPrincipal() instanceof SecurityUser sessionUser)) {
            chain.doFilter(request, response);
            return;
        }

        Optional<SecurityUser> account = userDetailsService.loadById(sessionUser.getId())
                .filter(user -> user.isEnabled() && user.isAdmin()
                        && Objects.equals(user.getPassword(), sessionUser.getPassword()));
        if (account.isEmpty()) {
            logoutHandler.logout(request, response, current);
            response.sendRedirect(request.getContextPath() + LOGIN_PATH + "?expired=true");
            return;
        }

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                account.get(), null, account.get().getAuthorities()));
        SecurityContextHolder.setContext(context);
        chain.doFilter(request, response);
    }
}
